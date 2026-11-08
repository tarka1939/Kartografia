package dev.kartografia.routing.bench;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.kartografia.routing.MiniGraph;
import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.graph.Geo;
import dev.kartografia.routing.graph.RoutingGraph;
import dev.kartografia.routing.graph.StronglyConnectedComponents;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PairSamplerTest {

    static final List<Bucket> BUCKETS = List.of(new Bucket("near", 1, 300), new Bucket("far", 300, 5000));

    static RoutingGraph graph;
    static int[] candidates;

    @BeforeAll
    static void setUp() {
        graph = RoutingGraph.from(MiniGraph.build(), Profile.FOOT);
        int[] ids = StronglyConnectedComponents.componentIds(graph);
        int largest = StronglyConnectedComponents.largestId(ids);
        candidates = java.util.stream.IntStream.range(0, ids.length).filter(n -> ids[n] == largest).toArray();
    }

    @Test
    void sameSeedGivesTheSamePairsAndAnotherSeedDoesNot() {
        List<Pair> a = PairSampler.sample(graph, candidates, 42, BUCKETS, 5);
        List<Pair> b = PairSampler.sample(graph, candidates, 42, BUCKETS, 5);
        List<Pair> c = PairSampler.sample(graph, candidates, 43, BUCKETS, 5);
        assertThat(a).isEqualTo(b);
        assertThat(a).isNotEqualTo(c);
    }

    @Test
    void everyBucketHasExactlyTheRequestedCountAndPairsFitTheirBucket() {
        List<Pair> pairs = PairSampler.sample(graph, candidates, 7, BUCKETS, 5);
        assertThat(pairs).hasSize(10);
        for (int bucket = 0; bucket < BUCKETS.size(); bucket++) {
            final int bi = bucket;
            List<Pair> inBucket = pairs.stream().filter(p -> p.bucket() == bi).toList();
            assertThat(inBucket).hasSize(5);
            for (Pair p : inBucket) {
                double d = Geo.haversineMeters(graph.lat(p.source()), graph.lon(p.source()), graph.lat(p.target()), graph.lon(p.target()));
                assertThat(d).isGreaterThanOrEqualTo(BUCKETS.get(bi).minM()).isLessThan(BUCKETS.get(bi).maxM());
            }
        }
    }

    @Test
    void pairsUseOnlyCandidatesAreDistinctAndNeverFromANodeToItself() {
        Set<Integer> allowed = new HashSet<>();
        for (int c : candidates) allowed.add(c);
        List<Pair> pairs = PairSampler.sample(graph, candidates, 11, BUCKETS, 5);
        Set<List<Integer>> seen = new HashSet<>();
        for (Pair p : pairs) {
            assertThat(allowed).contains(p.source(), p.target());
            assertThat(p.source()).isNotEqualTo(p.target());
            assertThat(seen.add(List.of(p.source(), p.target()))).as("duplicate pair %s", p).isTrue();
        }
    }

    @Test
    void impossibleBucketFailsAndNamesTheBucket() {
        List<Bucket> impossible = List.of(new Bucket("transatlantic", 1_000_000, 2_000_000));
        assertThatThrownBy(() -> PairSampler.sample(graph, candidates, 1, impossible, 3))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("transatlantic");
    }
}
