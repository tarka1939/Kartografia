package dev.kartografia.routing;

import dev.kartografia.routing.importer.BoundingBox;
import dev.kartografia.routing.importer.GraphBuilder;
import dev.kartografia.routing.importer.ImportedGraph;
import dev.kartografia.routing.importer.OsmXmlReader;
import java.nio.file.Path;

/** The hand-made test network {@code mini.osm} (see the comment in that file), built in memory. */
public final class MiniGraph {

    public static final BoundingBox BBOX = new BoundingBox(54.340, 18.640, 54.370, 18.680);

    private MiniGraph() {
    }

    public static Path file() {
        try {
            return Path.of(MiniGraph.class.getResource("/mini.osm").toURI());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static ImportedGraph build() {
        try {
            return GraphBuilder.build(new OsmXmlReader().read(file(), BBOX));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
