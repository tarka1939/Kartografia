package dev.kartografia.routing.bench;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import dev.kartografia.routing.MiniGraph;
import dev.kartografia.routing.algo.Dijkstra;
import dev.kartografia.routing.algo.PathResult;
import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.graph.RoutingGraph;
import dev.kartografia.routing.graph.StronglyConnectedComponents;
import dev.kartografia.routing.importer.ImportedGraph;
import dev.kartografia.routing.importer.Neo4jGraphWriter;
import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Session;
import org.neo4j.driver.Values;
import org.testcontainers.containers.Neo4jContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class GdsEngineIntegrationTest {

    @Container
    static final Neo4jContainer<?> NEO4J = new Neo4jContainer<>("neo4j:5.26-community")
            .withAdminPassword("test-password")
            .withEnv("NEO4J_PLUGINS", "[\"graph-data-science\"]")
            .withStartupTimeout(Duration.ofMinutes(5));

    static Driver driver;
    static ImportedGraph imported;

    @BeforeAll
    static void setUp() {
        driver = GraphDatabase.driver(NEO4J.getBoltUrl(), AuthTokens.basic("neo4j", "test-password"));
        imported = MiniGraph.build();
        new Neo4jGraphWriter(driver).replaceGraph(imported);
    }

    @AfterAll
    static void tearDown() {
        driver.close();
    }

    @Test
    void gdsDijkstraOnOurArcsReturnsOurCostForSampledPairsAndDropsItsProjection() {
        for (Profile profile : Profile.values()) {
            RoutingGraph g = RoutingGraph.from(imported, profile);
            int[] ids = StronglyConnectedComponents.componentIds(g);
            int largest = StronglyConnectedComponents.largestId(ids);
            int[] candidates = IntStream.range(0, ids.length).filter(n -> ids[n] == largest).toArray();
            List<Bucket> buckets = List.of(new Bucket("all", 1, 5000));
            List<Pair> pairs = PairSampler.sample(g, candidates, 5, buckets, 8);

            String label = profile.name().toLowerCase();
            try (GdsEngine gds = GdsEngine.create(driver, g, label)) {
                for (Pair p : pairs) {
                    PathResult ours = new Dijkstra().find(g, p.source(), p.target());
                    Outcome theirs = gds.route(p);
                    assertThat(theirs.found()).isEqualTo(ours.found());
                    assertThat(theirs.cost()).isCloseTo(ours.cost(), within(1e-6));
                    assertThat(theirs.nanos()).isPositive();
                }
                assertThat(gds.roundTrip().route(pairs.get(0)).nanos()).isPositive();
                assertThat(gds.roundTrip().comparable()).isFalse();
            }
            try (Session s = driver.session()) {
                boolean exists = s.run("CALL gds.graph.exists($n) YIELD exists RETURN exists",
                        Values.parameters("n", GdsEngine.projectionName(label))).single().get("exists").asBoolean();
                assertThat(exists).isFalse();
            }
        }
    }
}
