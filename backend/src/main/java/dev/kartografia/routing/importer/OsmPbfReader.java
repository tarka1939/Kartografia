package dev.kartografia.routing.importer;

import com.wolt.osm.parallelpbf.ParallelBinaryParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads a PBF extract in two passes (see ADR-0002). parallelpbf calls our callbacks from several threads and does
 * not deliver blocks in file order, so we cannot rely on "nodes come before ways" and use thread-safe collections:
 * <ol>
 *   <li>pass 1: routable highway ways and the ids of the nodes they reference;</li>
 *   <li>pass 2: coordinates of those nodes, only when they lie inside the bounding box.</li>
 * </ol>
 */
public class OsmPbfReader implements OsmReader {

    private static final int THREADS = Math.max(2, Runtime.getRuntime().availableProcessors() / 2);

    @Override
    public OsmData read(Path file, BoundingBox bbox) throws IOException {
        List<OsmWay> ways = new ArrayList<>();
        Set<Long> neededNodes = ConcurrentHashMap.newKeySet();

        try (InputStream in = Files.newInputStream(file)) {
            new ParallelBinaryParser(in, THREADS)
                    .onWay(w -> {
                        Map<String, String> tags = new HashMap<>(w.getTags());
                        if (WayClassifier.classify(tags).isEmpty()) return;
                        long[] ids = w.getNodes().stream().mapToLong(Long::longValue).toArray();
                        synchronized (ways) {
                            ways.add(new OsmWay(w.getId(), ids, tags));
                        }
                        for (long id : ids) neededNodes.add(id);
                    })
                    .parse();
        }
        // Parallel delivery order is arbitrary; sort so that imports are deterministic.
        ways.sort(Comparator.comparingLong(OsmWay::id));

        Map<Long, Coord> nodes = new ConcurrentHashMap<>();
        try (InputStream in = Files.newInputStream(file)) {
            new ParallelBinaryParser(in, THREADS)
                    .onNode(n -> {
                        if (neededNodes.contains(n.getId()) && bbox.contains(n.getLat(), n.getLon())) {
                            nodes.put(n.getId(), new Coord(n.getLat(), n.getLon()));
                        }
                    })
                    .parse();
        }
        return new OsmData(nodes, ways);
    }
}
