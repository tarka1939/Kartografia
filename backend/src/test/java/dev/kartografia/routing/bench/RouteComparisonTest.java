package dev.kartografia.routing.bench;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;

class RouteComparisonTest {

    static final List<Bucket> BUCKETS = List.of(new Bucket("b0", 0, 100), new Bucket("b1", 100, 200));

    static RouteMetrics m(double distance, double time) {
        return new RouteMetrics(true, distance, time);
    }

    static final RouteMetrics NONE = new RouteMetrics(false, Double.NaN, Double.NaN);

    @Test
    void ratiosAreTheirsDividedByOursWithMedianAndNearestRankPercentiles() {
        List<Pair> pairs = List.of(new Pair(0, 1, 0), new Pair(1, 2, 0), new Pair(2, 3, 0));
        RouteMetrics[] ours = {m(1000, 100), m(2000, 200), m(4000, 400)};
        RouteMetrics[] theirs = {m(1100, 90), m(1800, 220), m(4400, 360)};

        Comparison c = RouteComparison.compute("bike", "graphhopper-flex", BUCKETS.subList(0, 1), pairs, ours, theirs);

        BucketComparison b = c.buckets().get(0);
        // distance ratios 1.1, 0.9, 1.1 -> median 1.1, p5 = rank ceil(0.15) = 1 -> 0.9, p95 = rank 3 -> 1.1
        assertThat(b.pairs()).isEqualTo(3);
        assertThat(b.notFound()).isZero();
        assertThat(b.medianDistanceRatio()).isCloseTo(1.1, within(1e-12));
        assertThat(b.p5DistanceRatio()).isCloseTo(0.9, within(1e-12));
        assertThat(b.p95DistanceRatio()).isCloseTo(1.1, within(1e-12));
        // time ratios 0.9, 1.1, 0.9 -> median 0.9
        assertThat(b.medianTimeRatio()).isCloseTo(0.9, within(1e-12));
        assertThat(c.profile()).isEqualTo("bike");
        assertThat(c.engine()).isEqualTo("graphhopper-flex");
    }

    @Test
    void pairsWithoutAGraphHopperRouteAreCountedAndLeftOutOfTheRatios() {
        List<Pair> pairs = List.of(new Pair(0, 1, 0), new Pair(1, 2, 0), new Pair(2, 3, 1), new Pair(3, 4, 1));
        RouteMetrics[] ours = {m(1000, 100), m(1000, 100), m(500, 50), m(500, 50)};
        RouteMetrics[] theirs = {m(2000, 100), NONE, NONE, NONE};

        Comparison c = RouteComparison.compute("foot", "graphhopper-flex", BUCKETS, pairs, ours, theirs);

        BucketComparison first = c.buckets().get(0);
        assertThat(first.pairs()).isEqualTo(2);
        assertThat(first.notFound()).isEqualTo(1);
        assertThat(first.medianDistanceRatio()).isEqualTo(2.0);
        BucketComparison second = c.buckets().get(1);
        assertThat(second.pairs()).isEqualTo(2);
        assertThat(second.notFound()).isEqualTo(2);
        assertThat(second.medianDistanceRatio()).isNaN();
        assertThat(second.medianTimeRatio()).isNaN();
    }

    @Test
    void bucketsAreSeparate() {
        List<Pair> pairs = List.of(new Pair(0, 1, 0), new Pair(1, 2, 1));
        RouteMetrics[] ours = {m(1000, 100), m(1000, 100)};
        RouteMetrics[] theirs = {m(1000, 100), m(3000, 300)};
        Comparison c = RouteComparison.compute("bike", "x", BUCKETS, pairs, ours, theirs);
        assertThat(c.buckets().get(0).medianDistanceRatio()).isEqualTo(1.0);
        assertThat(c.buckets().get(1).medianDistanceRatio()).isEqualTo(3.0);
        assertThat(c.buckets()).extracting(BucketComparison::bucket).containsExactly("b0", "b1");
    }

    @Test
    void oursMustHaveARouteBecauseTheSampledPairsAreInOneComponent() {
        List<Pair> pairs = List.of(new Pair(0, 1, 0));
        assertThatThrownBy(() -> RouteComparison.compute("bike", "x", BUCKETS, pairs, new RouteMetrics[] {NONE}, new RouteMetrics[] {m(1, 1)}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void markdownTableHasHandCheckedRowsInBothLanguages() {
        Comparison c = new Comparison("bike", "graphhopper-flex", List.of(
                new BucketComparison("b0", 100, 2, 1.1, 0.9, 1.25, 0.95),
                new BucketComparison("b1", 100, 100, Double.NaN, Double.NaN, Double.NaN, Double.NaN)));
        String en = ReportWriter.comparisonMarkdown(List.of(c), Lang.EN);
        assertThat(en).contains("graphhopper-flex").contains("bike");
        assertThat(en).contains("| b0 | 100 | 2 | 1.10 (0.90 - 1.25) | 0.95 |");
        assertThat(en).contains("| b1 | 100 | 100 | – | – |");
        String pl = ReportWriter.comparisonMarkdown(List.of(c), Lang.PL);
        assertThat(pl).contains("| b0 | 100 | 2 | 1.10 (0.90 - 1.25) | 0.95 |");
        assertThat(pl).isNotEqualTo(en);
    }
}
