package dev.kartografia.routing.algo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.graph.RoutingGraph;
import dev.kartografia.routing.importer.BoundingBox;
import dev.kartografia.routing.importer.GraphBuilder;
import dev.kartografia.routing.importer.ImportedGraph;
import dev.kartografia.routing.importer.Neo4jGraphWriter;
import dev.kartografia.routing.importer.OsmXmlReader;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

/**
 * Oracle check: our Dijkstra must return the same cost as gds.shortestPath.dijkstra on the same arcs and weights.
 * Arc construction itself is covered by RoutingGraphTest; this test checks the search algorithm against an
 * independent implementation, for every ordered pair of junctions of the mini network.
 */
@Testcontainers(disabledWithoutDocker = true)
class GdsOracleIntegrationTest {

    @Container
    static final Neo4jContainer<?> NEO4J = new Neo4jContainer<>("neo4j:5.26-community")
            .withAdminPassword("test-password")
            .withEnv("NEO4J_PLUGINS", "[\"graph-data-science\"]")
            .withStartupTimeout(Duration.ofMinutes(5));

    static Driver driver;
    static ImportedGraph imported;

    @BeforeAll
    static void setUp() throws Exception {
        driver = GraphDatabase.driver(NEO4J.getBoltUrl(), AuthTokens.basic("neo4j", "test-password"));
        Path mini = Path.of(GdsOracleIntegrationTest.class.getResource("/mini.osm").toURI());
        imported = GraphBuilder.build(new OsmXmlReader().read(mini, new BoundingBox(54.340, 18.640, 54.370, 18.680)));
        new Neo4jGraphWriter(driver).replaceGraph(imported);
    }

    @AfterAll
    static void tearDown() {
        driver.close();
    }

    @Test
    void ourDijkstraMatchesGdsForBothProfiles() {
        for (Profile profile : Profile.values()) {
            RoutingGraph g = RoutingGraph.from(imported, profile);
            String rel = "ARC_" + profile.name();
            String graphName = "g_" + profile.name().toLowerCase();
            try (Session session = driver.session()) {
                writeArcs(session, g, rel);
                session.run("CALL gds.graph.project($name, 'Junction', $rel, {relationshipProperties: 'cost'})",
                        Values.parameters("name", graphName, "rel", rel)).consume();

                int compared = 0;
                for (int s = 0; s < g.nodeCount(); s++) {
                    for (int t = 0; t < g.nodeCount(); t++) {
                        if (s == t) continue;
                        PathResult ours = new Dijkstra().find(g, s, t);
                        var rows = session.run(
                                "MATCH (a:Junction {osm_id: $s}), (b:Junction {osm_id: $t}) "
                                        + "CALL gds.shortestPath.dijkstra.stream($name, {sourceNode: a, targetNode: b, "
                                        + "relationshipWeightProperty: 'cost'}) YIELD totalCost RETURN totalCost",
                                Values.parameters("s", g.osmId(s), "t", g.osmId(t), "name", graphName)).list();
                        if (ours.found()) {
                            assertThat(rows).as("%s %d->%d", profile, g.osmId(s), g.osmId(t)).hasSize(1);
                            assertThat(rows.get(0).get("totalCost").asDouble())
                                    .as("%s %d->%d", profile, g.osmId(s), g.osmId(t))
                                    .isCloseTo(ours.cost(), within(1e-6));
                        } else {
                            assertThat(rows).as("%s %d->%d unreachable", profile, g.osmId(s), g.osmId(t)).isEmpty();
                        }
                        compared++;
                    }
                }
                assertThat(compared).isEqualTo(g.nodeCount() * (g.nodeCount() - 1));
                session.run("CALL gds.graph.drop($name)", Values.parameters("name", graphName)).consume();
            }
        }
    }

    /** Copies our arcs (with their computed costs) into Neo4j so GDS sees exactly the same weighted graph. */
    private static void writeArcs(Session session, RoutingGraph g, String relType) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int arc = 0; arc < g.arcCount(); arc++) {
            Map<String, Object> r = new HashMap<>();
            r.put("from", g.osmId(g.tail(arc)));
            r.put("to", g.osmId(g.head(arc)));
            r.put("cost", g.cost(arc));
            rows.add(r);
        }
        session.run("UNWIND $rows AS r MATCH (a:Junction {osm_id: r.from}), (b:Junction {osm_id: r.to}) "
                        + "CREATE (a)-[:" + relType + " {cost: r.cost}]->(b)",
                Values.parameters("rows", rows)).consume();
    }
}
