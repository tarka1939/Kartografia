package dev.kartografia.routing.bench;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.kartografia.routing.MiniGraph;
import dev.kartografia.routing.algo.AStar;
import dev.kartografia.routing.algo.BidirectionalAStar;
import dev.kartografia.routing.algo.Dijkstra;
import dev.kartografia.routing.cost.Heuristic;
import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.graph.RoutingGraph;
import dev.kartografia.routing.graph.StronglyConnectedComponents;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class BenchmarkRunnerTest {

    static final List<Bucket> BUCKETS = List.of(new Bucket("near", 1, 300), new Bucket("far", 300, 5000));

    /** Records every call; the n-th call for a pair takes n milliseconds, so warm-up calls are recognisable. */
    static class FakeEngine implements Engine {
        final String name;
        final double costOffset;
        final boolean found;
        final List<String> log;
        final Map<Pair, Integer> calls = new HashMap<>();

        FakeEngine(String name, List<String> log, double costOffset, boolean found) {
            this.name = name;
            this.log = log;
            this.costOffset = costOffset;
            this.found = found;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public Outcome route(Pair pair) {
            int n = calls.merge(pair, 1, Integer::sum);
            log.add(name + ":" + pair.source());
            return new Outcome(found, 100.0 + pair.source() + costOffset, n * 1_000_000L, 10 * n);
        }
    }

    static List<Pair> fourPairs() {
        return List.of(new Pair(0, 1, 0), new Pair(1, 2, 0), new Pair(2, 3, 1), new Pair(3, 4, 1));
    }

    @Test
    void ownAlgorithmsAgreeOnEverySampledPairOfTheMiniNetwork() {
        RoutingGraph g = RoutingGraph.from(MiniGraph.build(), Profile.FOOT);
        int[] ids = StronglyConnectedComponents.componentIds(g);
        int largest = StronglyConnectedComponents.largestId(ids);
        int[] candidates = IntStream.range(0, ids.length).filter(n -> ids[n] == largest).toArray();
        List<Pair> pairs = PairSampler.sample(g, candidates, 42, BUCKETS, 5);

        List<Engine> engines = List.of(
                new OwnEngine(new Dijkstra(), g),
                new OwnEngine(new AStar(Heuristic.haversine(Profile.FOOT)), g),
                new OwnEngine(new BidirectionalAStar(Heuristic.haversine(Profile.FOOT)), g));
        BenchmarkResult result = new BenchmarkRunner(1, 2).run("foot", engines, pairs, BUCKETS);

        assertThat(result.engines()).extracting(EngineResult::name).containsExactly("dijkstra", "astar", "bidirectional-astar");
        for (EngineResult e : result.engines()) {
            assertThat(e.cells()).hasSize(2);
            for (Cell c : e.cells()) {
                assertThat(c.pairs()).isEqualTo(5);
                assertThat(c.medianSettled()).isGreaterThan(0);
                assertThat(c.medianMs()).isGreaterThanOrEqualTo(0);
                assertThat(c.p95Ms()).isGreaterThanOrEqualTo(c.medianMs());
            }
        }
    }

    @Test
    void differentCostsAbortTheRunAndNameThePairAndBothEngines() {
        List<String> log = new ArrayList<>();
        List<Engine> engines = List.of(new FakeEngine("good", log, 0, true), new FakeEngine("bad", log, 1.0, true));
        assertThatThrownBy(() -> new BenchmarkRunner(0, 1).run("foot", engines, fourPairs(), BUCKETS))
                .isInstanceOf(DisagreementException.class)
                .hasMessageContaining("good")
                .hasMessageContaining("bad")
                .hasMessageContaining("0->1");
    }

    @Test
    void foundVersusNotFoundIsADisagreement() {
        List<String> log = new ArrayList<>();
        List<Engine> engines = List.of(new FakeEngine("a", log, 0, true), new FakeEngine("b", log, 0, false));
        assertThatThrownBy(() -> new BenchmarkRunner(0, 1).run("foot", engines, fourPairs(), BUCKETS))
                .isInstanceOf(DisagreementException.class);
    }

    @Test
    void engineThatDoesNotCompareCostsIsNotChecked() {
        List<String> log = new ArrayList<>();
        FakeEngine probe = new FakeEngine("probe", log, 99.0, true) {
            @Override
            public boolean comparable() {
                return false;
            }
        };
        List<Engine> engines = List.of(new FakeEngine("a", log, 0, true), probe);
        BenchmarkResult r = new BenchmarkRunner(0, 1).run("foot", engines, fourPairs(), BUCKETS);
        assertThat(r.engines()).extracting(EngineResult::comparable).containsExactly(true, false);
    }

    @Test
    void warmUpPassesAreRunButNotRecordedAndTheMedianIsPerPair() {
        List<String> log = new ArrayList<>();
        // 2 warm-up calls take 1 ms and 2 ms; the 3 measured calls take 3, 4 and 5 ms, so the median per pair is 4 ms.
        BenchmarkResult r = new BenchmarkRunner(2, 3).run("foot", List.of(new FakeEngine("a", log, 0, true)), fourPairs(), BUCKETS);
        assertThat(log).hasSize(5 * 4);
        for (Cell c : r.engines().get(0).cells()) {
            assertThat(c.medianMs()).isEqualTo(4.0);
            assertThat(c.p95Ms()).isEqualTo(4.0);
            assertThat(c.meanMs()).isEqualTo(4.0);
            assertThat(c.medianSettled()).isEqualTo(40.0);
            assertThat(c.pairs()).isEqualTo(2);
        }
    }

    @Test
    void engineOrderRotatesFromPassToPass() {
        List<String> log = new ArrayList<>();
        List<Engine> engines = List.of(new FakeEngine("a", log, 0, true), new FakeEngine("b", log, 0, true));
        new BenchmarkRunner(1, 1).run("foot", engines, fourPairs(), BUCKETS);
        // pass 0: a over all four pairs, then b; pass 1: b first, then a
        assertThat(log).containsExactly(
                "a:0", "a:1", "a:2", "a:3", "b:0", "b:1", "b:2", "b:3",
                "b:0", "b:1", "b:2", "b:3", "a:0", "a:1", "a:2", "a:3");
    }

    @Test
    void resultOrderFollowsTheOrderOfTheEnginesGiven() {
        List<String> log = new ArrayList<>();
        List<Engine> engines = List.of(new FakeEngine("a", log, 0, true), new FakeEngine("b", log, 0, true));
        BenchmarkResult r = new BenchmarkRunner(0, 2).run("foot", engines, fourPairs(), BUCKETS);
        assertThat(r.engines()).extracting(EngineResult::name).containsExactly("a", "b");
        assertThat(r.profile()).isEqualTo("foot");
    }
}
