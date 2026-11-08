package dev.kartografia.routing.importer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class WayClassifierTest {

    private static Optional<WayAccess> classify(String... kv) {
        var tags = new java.util.HashMap<String, String>();
        for (int i = 0; i < kv.length; i += 2) tags.put(kv[i], kv[i + 1]);
        return WayClassifier.classify(tags);
    }

    @Test
    void residentialStreetIsOpenToBothAndTwoWay() {
        var a = classify("highway", "residential").orElseThrow();
        assertThat(a.foot()).isTrue();
        assertThat(a.bike()).isTrue();
        assertThat(a.bikeOneWay()).isFalse();
        assertThat(a.reversed()).isFalse();
    }

    @Test
    void motorwayAndTrunkAreExcluded() {
        assertThat(classify("highway", "motorway")).isEmpty();
        assertThat(classify("highway", "motorway_link")).isEmpty();
        assertThat(classify("highway", "trunk")).isEmpty();
    }

    @Test
    void nonRoutableOrMissingHighwayIsExcluded() {
        assertThat(classify("building", "yes")).isEmpty();
        assertThat(classify("highway", "construction")).isEmpty();
        assertThat(classify("highway", "proposed")).isEmpty();
    }

    @Test
    void privateAccessBlocksBothUnlessOverridden() {
        assertThat(classify("highway", "service", "access", "private")).isEmpty();
        var a = classify("highway", "service", "access", "private", "foot", "yes").orElseThrow();
        assertThat(a.foot()).isTrue();
        assertThat(a.bike()).isFalse();
    }

    @Test
    void footwayAndStepsAreForPedestriansOnly() {
        var f = classify("highway", "footway").orElseThrow();
        assertThat(f.foot()).isTrue();
        assertThat(f.bike()).isFalse();
        var s = classify("highway", "steps").orElseThrow();
        assertThat(s.foot()).isTrue();
        assertThat(s.bike()).isFalse();
    }

    @Test
    void footwayWithBicycleDesignatedAllowsBikes() {
        var a = classify("highway", "footway", "bicycle", "designated").orElseThrow();
        assertThat(a.bike()).isTrue();
    }

    @Test
    void cycleway_allowsFootUnlessForbidden() {
        assertThat(classify("highway", "cycleway").orElseThrow().foot()).isTrue();
        assertThat(classify("highway", "cycleway", "foot", "no").orElseThrow().foot()).isFalse();
    }

    @Test
    void bicycleNoBlocksBikesOnly() {
        var a = classify("highway", "residential", "bicycle", "no").orElseThrow();
        assertThat(a.bike()).isFalse();
        assertThat(a.foot()).isTrue();
    }

    @Test
    void onewayYesIsOneWayForBikesButNotPedestrians() {
        var a = classify("highway", "residential", "oneway", "yes").orElseThrow();
        assertThat(a.bikeOneWay()).isTrue();
        assertThat(a.reversed()).isFalse();
        assertThat(a.foot()).isTrue();
    }

    @Test
    void onewayMinusOneIsReversed() {
        var a = classify("highway", "residential", "oneway", "-1").orElseThrow();
        assertThat(a.bikeOneWay()).isTrue();
        assertThat(a.reversed()).isTrue();
    }

    @Test
    void roundaboutIsOneWay() {
        var a = classify("highway", "residential", "junction", "roundabout").orElseThrow();
        assertThat(a.bikeOneWay()).isTrue();
        assertThat(a.reversed()).isFalse();
    }

    @Test
    void onewayBicycleNoMakesBikesTwoWay() {
        var a = classify("highway", "residential", "oneway", "yes", "oneway:bicycle", "no").orElseThrow();
        assertThat(a.bikeOneWay()).isFalse();
    }

    @Test
    void oppositeCyclewayMakesBikesTwoWay() {
        var a = classify("highway", "residential", "oneway", "yes", "cycleway", "opposite_lane").orElseThrow();
        assertThat(a.bikeOneWay()).isFalse();
        var b = classify("highway", "residential", "oneway", "yes", "cycleway:left", "opposite_track").orElseThrow();
        assertThat(b.bikeOneWay()).isFalse();
    }

    @Test
    void onewayBicycleYesForcesOneWay() {
        var a = classify("highway", "residential", "oneway:bicycle", "yes").orElseThrow();
        assertThat(a.bikeOneWay()).isTrue();
    }

    @Test
    void reversedOneWayWithBicycleNoIsTwoWayAndNotReversed() {
        // Two-way for bikes means direction is irrelevant; keep the way direction as drawn.
        var a = classify("highway", "residential", "oneway", "-1", "oneway:bicycle", "no").orElseThrow();
        assertThat(a.bikeOneWay()).isFalse();
        assertThat(a.reversed()).isFalse();
    }
}
