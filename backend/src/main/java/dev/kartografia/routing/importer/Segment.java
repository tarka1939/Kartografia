package dev.kartografia.routing.importer;

/**
 * A graph edge between two junctions. Stored in the direction bikes may ride; pedestrians ignore one-ways.
 *
 * @param segId    unique id, "wayId:index" (index counts the segments of that way)
 * @param geometry flat [lat0, lon0, lat1, lon1, ...] including both endpoints
 */
public record Segment(String segId, long wayId, long fromOsmId, long toOsmId, String highway, String surface,
                      String oneway, boolean foot, boolean bike, boolean bikeOneWay, double lengthM,
                      double[] geometry) {
}
