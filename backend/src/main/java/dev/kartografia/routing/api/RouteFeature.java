package dev.kartografia.routing.api;

import io.swagger.v3.oas.annotations.media.Schema;

/** A GeoJSON Feature holding the route as a LineString, plus statistics. */
public record RouteFeature(String type, Geometry geometry, Properties properties) {

    public static final String FEATURE = "Feature";

    @Schema(description = "GeoJSON LineString. Positions are [longitude, latitude].")
    public record Geometry(String type, double[][] coordinates) {
        public static final String LINE_STRING = "LineString";
    }

    @Schema(description = "A request point moved to the nearest junction of the routable network.")
    public record SnappedPoint(
            @Schema(description = "Latitude of the junction the route starts or ends at") double lat,
            @Schema(description = "Longitude of that junction") double lon,
            @Schema(description = "Distance from the requested point to the junction, metres") double snapDistanceM) {
    }

    public record Properties(
            @Schema(description = "foot or bike") String profile,
            @Schema(description = "dijkstra, astar or bidirectional-astar") String algorithm,
            @Schema(description = "Route length in metres") double distanceM,
            @Schema(description = "Estimated travel time in seconds: the cost the search minimised") double durationS,
            @Schema(description = "Nodes the search finalised (both directions summed): the 'visited nodes' statistic") int settledNodes,
            @Schema(description = "Search time in milliseconds; excludes snapping, geometry and HTTP") double computeMs,
            SnappedPoint start,
            SnappedPoint end) {
    }
}
