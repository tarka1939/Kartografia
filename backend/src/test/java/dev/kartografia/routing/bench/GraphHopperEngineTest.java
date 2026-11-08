package dev.kartografia.routing.bench;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import dev.kartografia.routing.MiniGraph;
import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.graph.Geo;
import dev.kartografia.routing.graph.RoutingGraph;
import dev.kartografia.routing.graph.StronglyConnectedComponents;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** GraphHopper has its own cost model, so these tests check plausibility and internal consistency, not equality with our costs. */
class GraphHopperEngineTest {

    @TempDir
    Path cache;

    @Test
    void routesTheMiniNetworkPlausiblyAndContractionHierarchiesAgreeWithTheFlexibleSearch() throws Exception {
        // GraphHopper's reader does not accept the explanatory comment block at the top of the fixture, so it gets a copy without comments.
        Path osm = cache.resolve("mini-no-comments.osm");
        Files.writeString(osm, Files.readString(MiniGraph.file()).replaceAll("(?s)<!--.*?-->", ""));
        try (GraphHopperEngines gh = GraphHopperEngines.create(osm, cache.resolve("gh"))) {
            for (Profile profile : Profile.values()) {
                String label = profile.name().toLowerCase();
                RoutingGraph g = RoutingGraph.from(MiniGraph.build(), profile);
                int[] ids = StronglyConnectedComponents.componentIds(g);
                int largest = StronglyConnectedComponents.largestId(ids);
                int[] candidates = IntStream.range(0, ids.length).filter(n -> ids[n] == largest).toArray();
                List<Pair> pairs = PairSampler.sample(g, candidates, 3, List.of(new Bucket("all", 1, 5000)), 8);

                GraphHopperEngine flex = gh.flexible(g, label);
                GraphHopperEngine ch = gh.contractionHierarchies(g, label);
                assertThat(flex.name()).isEqualTo("graphhopper-flex");
                assertThat(ch.name()).isEqualTo("graphhopper-ch");
                assertThat(flex.comparable()).isFalse();

                int found = 0;
                for (Pair p : pairs) {
                    RouteMetrics a = flex.metrics(p);
                    RouteMetrics b = ch.metrics(p);
                    assertThat(b.found()).as("%s %s", label, p).isEqualTo(a.found());
                    if (!a.found()) continue;
                    found++;
                    double straight = Geo.haversineMeters(g.lat(p.source()), g.lon(p.source()), g.lat(p.target()), g.lon(p.target()));
                    assertThat(a.distanceM()).as("%s %s", label, p).isGreaterThanOrEqualTo(straight * 0.99);
                    assertThat(a.timeS()).isPositive();
                    assertThat(b.distanceM()).isCloseTo(a.distanceM(), within(1.0));
                    assertThat(flex.route(p).nanos()).isPositive();
                    assertThat(flex.route(p).found()).isTrue();
                }
                assertThat(found).as("pairs GraphHopper found a route for (%s)", label).isGreaterThan(0);
            }
        }
    }
}
