package dev.kartografia.routing.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import dev.kartografia.routing.MiniGraph;
import dev.kartografia.routing.api.RouteFeature;
import dev.kartografia.routing.api.RouteService;
import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.importer.ImportedGraph;
import dev.kartografia.routing.importer.Junction;
import dev.kartografia.routing.importer.Neo4jGraphWriter;
import dev.kartografia.routing.importer.Segment;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.testcontainers.containers.Neo4jContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Imports mini.osm into a real Neo4j, loads it back, and checks the loaded graph against the in-memory importer output. */
@Testcontainers(disabledWithoutDocker = true)
class Neo4jGraphLoaderIntegrationTest {

    @Container
    static final Neo4jContainer<?> NEO4J = new Neo4jContainer<>("neo4j:5.26-community").withAdminPassword("test-password");

    static Driver driver;
    static ImportedGraph built;
    static ImportedGraph loaded;

    @BeforeAll
    static void importAndLoad() {
        driver = GraphDatabase.driver(NEO4J.getBoltUrl(), AuthTokens.basic("neo4j", "test-password"));
        built = MiniGraph.build();
        new Neo4jGraphWriter(driver).replaceGraph(built);
        loaded = new Neo4jGraphLoader(driver).load();
    }

    @AfterAll
    static void close() {
        driver.close();
    }

    @Test
    void junctionsAreIdentical() {
        Comparator<Junction> byId = Comparator.comparingLong(Junction::osmId);
        assertThat(loaded.junctions().stream().sorted(byId).toList())
                .isEqualTo(built.junctions().stream().sorted(byId).toList());
    }

    @Test
    void segmentsAreIdenticalFieldByField() {
        Map<String, Segment> expected = built.segments().stream().collect(Collectors.toMap(Segment::segId, Function.identity()));
        assertThat(loaded.segments()).hasSameSizeAs(expected.values());
        for (Segment s : loaded.segments()) {
            Segment e = expected.get(s.segId());
            assertThat(e).as(s.segId()).isNotNull();
            assertThat(s.wayId()).isEqualTo(e.wayId());
            assertThat(s.fromOsmId()).isEqualTo(e.fromOsmId());
            assertThat(s.toOsmId()).isEqualTo(e.toOsmId());
            assertThat(s.highway()).isEqualTo(e.highway());
            assertThat(s.surface()).isEqualTo(e.surface());
            assertThat(s.oneway()).isEqualTo(e.oneway());
            assertThat(s.foot()).isEqualTo(e.foot());
            assertThat(s.bike()).isEqualTo(e.bike());
            assertThat(s.bikeOneWay()).isEqualTo(e.bikeOneWay());
            assertThat(s.lengthM()).isEqualTo(e.lengthM());
            assertThat(s.geometry()).isEqualTo(e.geometry());
        }
    }

    @Test
    void segmentsComeBackInAStableOrder() {
        List<String> ids = loaded.segments().stream().map(Segment::segId).toList();
        assertThat(ids).isSorted();
    }

    @Test
    void routingGraphsFromLoadedAndBuiltDataHaveTheSameShape() {
        for (Profile p : Profile.values()) {
            var a = RoutingGraph.from(built, p);
            var b = RoutingGraph.from(loaded, p);
            assertThat(b.nodeCount()).isEqualTo(a.nodeCount());
            assertThat(b.arcCount()).isEqualTo(a.arcCount());
            double sumA = 0;
            double sumB = 0;
            for (int arc = 0; arc < a.arcCount(); arc++) sumA += a.cost(arc);
            for (int arc = 0; arc < b.arcCount(); arc++) sumB += b.cost(arc);
            assertThat(sumB).isCloseTo(sumA, within(1e-9));
        }
    }

    @Test
    void endToEndRouteFromTheDatabaseGraph() {
        GraphStore store = new GraphStore();
        store.load(loaded);
        RouteFeature f = new RouteService(store, 500.0).route("54.350,18.650", "54.351,18.654", "bike", "bidirectional-astar");
        assertThat(f.geometry().coordinates()).hasDimensions(6, 2);
        assertThat(f.properties().distanceM()).isGreaterThan(300.0);
    }
}
