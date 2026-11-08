package dev.kartografia.routing.importer;

import java.util.List;
import java.util.Map;

/**
 * Result of reading an OSM file: highway ways (unclipped) and the coordinates of the nodes that lie inside the
 * bounding box. A way node missing from {@code nodes} is outside the box.
 */
public record OsmData(Map<Long, Coord> nodes, List<OsmWay> ways) {
}
