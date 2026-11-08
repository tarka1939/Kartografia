package dev.kartografia.routing.cost;

import static org.assertj.core.api.Assertions.assertThat;

import dev.kartografia.routing.graph.Geo;
import dev.kartografia.routing.graph.RoutingGraph;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProfileTest {

    private static final List<String> HIGHWAYS = List.of("primary", "secondary", "tertiary", "unclassified", "residential",
            "living_street", "service", "track", "path", "footway", "pedestrian", "steps", "cycleway", "bridleway",
            "corridor", "primary_link", "something_unknown");
    private static final List<String> SURFACES = java.util.Arrays.asList(null, "asphalt", "paved", "concrete",
            "paving_stones", "sett", "cobblestone", "compacted", "fine_gravel", "gravel", "unpaved", "dirt", "ground",
            "grass", "sand", "mud", "something_unknown");

    @Test
    void noSpeedExceedsTheProfileMaximum() {
        for (Profile p : Profile.values()) {
            for (String h : HIGHWAYS) {
                for (String s : SURFACES) {
                    double v = p.speedMps(h, s);
                    assertThat(v).as("%s %s %s", p, h, s).isPositive().isLessThanOrEqualTo(p.maxSpeedMps());
                }
            }
        }
    }

    @Test
    void maximumSpeedsAreWalkingAndCyclingPace() {
        assertThat(Profile.FOOT.maxSpeedMps()).isEqualTo(5.0 / 3.6);
        assertThat(Profile.BIKE.maxSpeedMps()).isEqualTo(18.0 / 3.6);
    }

    @Test
    void cyclewayIsFasterThanCobbledMainRoadForBikes() {
        assertThat(Profile.BIKE.speedMps("cycleway", "asphalt")).isGreaterThan(Profile.BIKE.speedMps("primary", "asphalt"));
        assertThat(Profile.BIKE.speedMps("residential", "sett")).isLessThan(Profile.BIKE.speedMps("residential", "asphalt"));
    }

    @Test
    void unpavedSurfacesAreSlower() {
        for (Profile p : Profile.values()) {
            assertThat(p.speedMps("path", "sand")).isLessThan(p.speedMps("path", "asphalt"));
            assertThat(p.speedMps("path", "gravel")).isLessThan(p.speedMps("path", "asphalt"));
        }
    }

    @Test
    void stepsAreSlowerThanFlatWalking() {
        assertThat(Profile.FOOT.speedMps("steps", null)).isLessThan(Profile.FOOT.speedMps("footway", null));
    }

    @Test
    void haversineHeuristicIsDistanceOverMaxSpeed() {
        RoutingGraph.Builder b = new RoutingGraph.Builder();
        b.addNode(1, 54.35, 18.65);
        b.addNode(2, 54.36, 18.66);
        RoutingGraph g = b.build();
        double metres = Geo.haversineMeters(54.35, 18.65, 54.36, 18.66);
        assertThat(Heuristic.haversine(Profile.BIKE).lowerBound(g, 0, 1)).isEqualTo(metres / Profile.BIKE.maxSpeedMps());
        assertThat(Heuristic.haversine(Profile.BIKE).lowerBound(g, 1, 0)).isEqualTo(metres / Profile.BIKE.maxSpeedMps());
        assertThat(Heuristic.ZERO.lowerBound(g, 0, 1)).isZero();
    }
}
