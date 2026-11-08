package dev.kartografia.routing.importer;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Turns OSM tags into foot / bike access and bike one-way information. Rules: ADR-0002. */
public final class WayClassifier {

    private static final Set<String> INCLUDED = Set.of(
            "primary", "primary_link", "secondary", "secondary_link", "tertiary", "tertiary_link",
            "unclassified", "residential", "living_street", "service", "track", "path",
            "footway", "pedestrian", "steps", "cycleway", "bridleway", "corridor");

    /** Not bikeable unless tagged bicycle=yes/designated/permissive. */
    private static final Set<String> NO_BIKE_BY_DEFAULT = Set.of(
            "footway", "pedestrian", "steps", "bridleway", "corridor");

    private static final Set<String> BLOCKING_ACCESS = Set.of(
            "no", "private", "customers", "delivery", "agricultural", "forestry", "military");

    private static final Set<String> EXPLICIT_YES = Set.of(
            "yes", "designated", "permissive", "official", "destination");

    private static final Set<String> ONEWAY_FORWARD = Set.of("yes", "true", "1");
    private static final Set<String> ONEWAY_REVERSE = Set.of("-1", "reverse");

    private enum Direction { NONE, FORWARD, REVERSE }

    private WayClassifier() {
    }

    /** Empty when the way is not routable for anybody. */
    public static Optional<WayAccess> classify(Map<String, String> tags) {
        String highway = tags.get("highway");
        if (highway == null || !INCLUDED.contains(highway)) return Optional.empty();

        boolean accessBlocked = BLOCKING_ACCESS.contains(tags.getOrDefault("access", ""));
        boolean foot = modeAllowed(tags.get("foot"), accessBlocked, true);
        boolean bike = modeAllowed(tags.get("bicycle"), accessBlocked, !NO_BIKE_BY_DEFAULT.contains(highway));
        if (!foot && !bike) return Optional.empty();

        Direction direction = bikeDirection(tags);
        boolean bikeOneWay = bike && direction != Direction.NONE && !bikesMayGoAgainstTraffic(tags);
        return Optional.of(new WayAccess(foot, bike, bikeOneWay, bikeOneWay && direction == Direction.REVERSE));
    }

    /** An explicit mode tag wins over the generic access tag, which wins over the highway default. */
    private static boolean modeAllowed(String modeTag, boolean accessBlocked, boolean highwayDefault) {
        if (modeTag != null && EXPLICIT_YES.contains(modeTag)) return true;
        if (modeTag != null && (modeTag.equals("no") || modeTag.equals("private"))) return false;
        if (accessBlocked) return false;
        return highwayDefault;
    }

    private static Direction bikeDirection(Map<String, String> tags) {
        String oneway = tags.get("oneway");
        if (oneway != null && ONEWAY_FORWARD.contains(oneway)) return Direction.FORWARD;
        if (oneway != null && ONEWAY_REVERSE.contains(oneway)) return Direction.REVERSE;
        if ("yes".equals(tags.get("oneway:bicycle"))) return Direction.FORWARD;
        if (oneway == null && "roundabout".equals(tags.get("junction"))) return Direction.FORWARD;
        return Direction.NONE;
    }

    /** oneway:bicycle=no or any cycleway* tag mentioning "opposite" lets bikes ride both ways. */
    private static boolean bikesMayGoAgainstTraffic(Map<String, String> tags) {
        if ("no".equals(tags.get("oneway:bicycle"))) return true;
        for (Map.Entry<String, String> e : tags.entrySet()) {
            if (e.getKey().startsWith("cycleway") && e.getValue().startsWith("opposite")) return true;
        }
        return false;
    }
}
