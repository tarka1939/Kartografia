package dev.kartografia.routing.importer;

import dev.kartografia.routing.graph.Geo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Converts raw OSM ways into a junction/segment graph.
 *
 * <ol>
 *   <li>Classify each way; drop the ones nobody may use.</li>
 *   <li>Clip each way to the nodes known to be inside the bbox, giving "pieces" of at least two nodes.</li>
 *   <li>Count how many times each node occurs over all pieces. A node is a junction when it occurs at least twice
 *       (roads meet, or a way touches itself) or when it is the first/last node of a piece.</li>
 *   <li>Cut every piece at its junctions; each part becomes a segment whose geometry keeps the intermediate nodes.</li>
 * </ol>
 */
public final class GraphBuilder {

    private record Piece(OsmWay way, WayAccess access, long[] nodeIds) {
    }

    private GraphBuilder() {
    }

    public static ImportedGraph build(OsmData data) {
        List<Piece> pieces = clip(data);

        // Invariant: uses.get(id) is the number of positions (over all pieces) at which node id appears.
        Map<Long, Integer> uses = new HashMap<>();
        for (Piece p : pieces) {
            for (long id : p.nodeIds()) uses.merge(id, 1, Integer::sum);
        }

        Map<Long, Junction> junctions = new LinkedHashMap<>();
        List<Segment> segments = new ArrayList<>();
        Map<Long, Integer> nextIndexPerWay = new HashMap<>();

        for (Piece p : pieces) {
            long[] ids = p.nodeIds();
            int start = 0;
            for (int i = 1; i < ids.length; i++) {
                boolean isCut = i == ids.length - 1 || uses.get(ids[i]) >= 2;
                if (!isCut) continue;
                int index = nextIndexPerWay.merge(p.way().id(), 1, Integer::sum) - 1;
                segments.add(segment(p, start, i, index, data.nodes()));
                addJunction(junctions, ids[start], data.nodes());
                addJunction(junctions, ids[i], data.nodes());
                start = i;
            }
        }
        return new ImportedGraph(new ArrayList<>(junctions.values()), segments);
    }

    /** Splits each routable way into maximal runs of nodes that are inside the bbox; runs shorter than 2 are dropped. */
    private static List<Piece> clip(OsmData data) {
        List<Piece> pieces = new ArrayList<>();
        for (OsmWay way : data.ways()) {
            Optional<WayAccess> access = WayClassifier.classify(way.tags());
            if (access.isEmpty()) continue;
            long[] ids = way.nodeIds();
            int runStart = -1;
            for (int i = 0; i <= ids.length; i++) {
                boolean known = i < ids.length && data.nodes().containsKey(ids[i]);
                if (known && runStart < 0) {
                    runStart = i;
                } else if (!known && runStart >= 0) {
                    if (i - runStart >= 2) {
                        pieces.add(new Piece(way, access.get(), java.util.Arrays.copyOfRange(ids, runStart, i)));
                    }
                    runStart = -1;
                }
            }
        }
        return pieces;
    }

    private static Segment segment(Piece p, int from, int to, int index, Map<Long, Coord> nodes) {
        int count = to - from + 1;
        double[] geometry = new double[count * 2];
        double length = 0;
        for (int k = 0; k < count; k++) {
            Coord c = nodes.get(p.nodeIds()[from + k]);
            geometry[2 * k] = c.lat();
            geometry[2 * k + 1] = c.lon();
            if (k > 0) {
                length += Geo.haversineMeters(geometry[2 * k - 2], geometry[2 * k - 1], c.lat(), c.lon());
            }
        }
        long fromId = p.nodeIds()[from];
        long toId = p.nodeIds()[to];
        if (p.access().reversed()) {
            // oneway=-1: traffic runs against the drawing direction, so flip the edge to keep from -> to = allowed.
            geometry = reversePairs(geometry);
            long tmp = fromId;
            fromId = toId;
            toId = tmp;
        }
        Map<String, String> tags = p.way().tags();
        return new Segment(p.way().id() + ":" + index, p.way().id(), fromId, toId, tags.get("highway"),
                tags.get("surface"), tags.get("oneway"), p.access().foot(), p.access().bike(),
                p.access().bikeOneWay(), length, geometry);
    }

    private static double[] reversePairs(double[] flat) {
        double[] out = new double[flat.length];
        int n = flat.length / 2;
        for (int k = 0; k < n; k++) {
            out[2 * k] = flat[2 * (n - 1 - k)];
            out[2 * k + 1] = flat[2 * (n - 1 - k) + 1];
        }
        return out;
    }

    private static void addJunction(Map<Long, Junction> junctions, long id, Map<Long, Coord> nodes) {
        junctions.computeIfAbsent(id, k -> new Junction(k, nodes.get(k).lat(), nodes.get(k).lon()));
    }
}
