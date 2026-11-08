package dev.kartografia.routing.cost;

import dev.kartografia.routing.importer.Segment;

/**
 * A travel profile: which segments it may use and how fast it moves on them. Cost of an arc is travel time in seconds
 * (length / speed), see ADR-0003.
 *
 * <p><b>Admissibility rule:</b> every speed returned by {@link #speedMps} must be at most {@link #maxSpeedMps()}.
 * The A* heuristic divides straight-line distance by {@code maxSpeedMps()}, so a faster speed anywhere would let an arc
 * be cheaper than the heuristic promises and A* would stop being optimal. {@code ProfileTest} checks this for all
 * highway and surface values.
 */
public enum Profile {

    FOOT(5.0),
    BIKE(18.0);

    private final double maxSpeedKmh;

    Profile(double maxSpeedKmh) {
        this.maxSpeedKmh = maxSpeedKmh;
    }

    /** Upper bound of {@link #speedMps}; the basis of the heuristic. */
    public double maxSpeedMps() {
        return maxSpeedKmh / 3.6;
    }

    /** May this profile use the segment at all (in at least one direction)? */
    public boolean allows(Segment s) {
        return this == FOOT ? s.foot() : s.bike();
    }

    /** Travelling from the segment's start to its end is always allowed when {@link #allows} is true. */
    public boolean allowsForward(Segment s) {
        return allows(s);
    }

    /** Pedestrians may walk against a one-way; bikes may not. */
    public boolean allowsBackward(Segment s) {
        return allows(s) && !(this == BIKE && s.bikeOneWay());
    }

    /** Travel time over the whole segment in seconds. */
    public double travelSeconds(Segment s) {
        return s.lengthM() / speedMps(s.highway(), s.surface());
    }

    /** Speed in m/s on a road class and surface (surface may be null = unknown, treated as paved). */
    public double speedMps(String highway, String surface) {
        double baseKmh = this == FOOT ? footKmh(highway) : bikeKmh(highway);
        return baseKmh / 3.6 * surfaceFactor(surface);
    }

    private static double footKmh(String highway) {
        return "steps".equals(highway) ? 3.0 : 5.0;
    }

    private double bikeKmh(String highway) {
        if (highway == null) return 12.0;
        return switch (highway) {
            case "cycleway" -> 18.0;
            case "residential", "tertiary", "tertiary_link", "unclassified" -> 16.0;
            case "living_street", "service", "secondary", "secondary_link" -> 14.0;
            case "primary", "primary_link", "track" -> 12.0;
            case "path" -> 10.0;
            case "footway", "pedestrian", "bridleway", "corridor" -> 8.0;
            case "steps" -> 3.0;
            default -> 12.0;
        };
    }

    /** Multiplier in (0, 1]: rough surfaces slow you down, never speed you up. */
    private double surfaceFactor(String surface) {
        if (surface == null) return 1.0;
        if (this == FOOT) {
            return switch (surface) {
                case "sand" -> 0.6;
                case "mud" -> 0.5;
                case "gravel", "fine_gravel", "compacted", "unpaved", "dirt", "ground", "earth", "grass" -> 0.85;
                case "sett", "cobblestone" -> 0.95;
                default -> 1.0;
            };
        }
        return switch (surface) {
            case "paving_stones" -> 0.9;
            case "compacted", "fine_gravel" -> 0.8;
            case "gravel" -> 0.65;
            case "sett", "cobblestone", "unpaved", "dirt", "ground", "earth", "grass" -> 0.6;
            case "sand", "mud" -> 0.4;
            default -> 1.0;
        };
    }
}
