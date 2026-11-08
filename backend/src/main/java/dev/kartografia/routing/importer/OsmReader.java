package dev.kartografia.routing.importer;

import java.io.IOException;
import java.nio.file.Path;

public interface OsmReader {

    OsmData read(Path file, BoundingBox bbox) throws IOException;

    /** Picks a reader from the file name: .pbf is PBF, .osm and .xml are XML. */
    static OsmReader forFile(Path file) {
        String name = file.getFileName().toString().toLowerCase();
        if (name.endsWith(".pbf")) return new OsmPbfReader();
        if (name.endsWith(".osm") || name.endsWith(".xml")) return new OsmXmlReader();
        throw new IllegalArgumentException("Unsupported OSM file type: " + name);
    }
}
