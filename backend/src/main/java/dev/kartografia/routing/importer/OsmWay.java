package dev.kartografia.routing.importer;

import java.util.Map;

/** A raw OSM way: ordered node ids plus tags. */
public record OsmWay(long id, long[] nodeIds, Map<String, String> tags) {
}
