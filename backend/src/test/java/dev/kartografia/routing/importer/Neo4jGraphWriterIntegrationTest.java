package dev.kartografia.routing.importer;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Values;
import org.testcontainers.containers.Neo4jContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class Neo4jGraphWriterIntegrationTest {

    @Container
    static final Neo4jContainer<?> NEO4J = new Neo4jContainer<>("neo4j:5.26-community").withAdminPassword("test-password");

    static Driver driver;
    static ImportedGraph graph;

    @BeforeAll
    static void setUp() throws Exception {
        driver = GraphDatabase.driver(NEO4J.getBoltUrl(), AuthTokens.basic("neo4j", "test-password"));
        Path mini = Path.of(Neo4jGraphWriterIntegrationTest.class.getResource("/mini.osm").toURI());
        graph = GraphBuilder.build(new OsmXmlReader().read(mini, GraphBuilderTest.BBOX));
    }

    @AfterAll
    static void tearDown() {
        driver.close();
    }

    @Test
    void importReportsCountsAndReimportIsIdempotent() {
        var writer = new Neo4jGraphWriter(driver);

        ImportReport first = writer.replaceGraph(graph);
        assertThat(first.junctions()).isEqualTo(18);
        assertThat(first.segments()).isEqualTo(16);

        ImportReport second = writer.replaceGraph(graph);
        assertThat(second).isEqualTo(first);
    }

    @Test
    void constraintAndIndexesExist() {
        new Neo4jGraphWriter(driver).replaceGraph(graph);
        try (var session = driver.session()) {
            long constraints = session.run("SHOW CONSTRAINTS YIELD labelsOrTypes WHERE 'Junction' IN labelsOrTypes RETURN count(*) AS c")
                    .single().get("c").asLong();
            assertThat(constraints).isEqualTo(1);
            long indexes = session.run("SHOW INDEXES YIELD type, labelsOrTypes WHERE type = 'POINT' AND 'Junction' IN labelsOrTypes RETURN count(*) AS c")
                    .single().get("c").asLong();
            assertThat(indexes).isEqualTo(1);
        }
    }

    @Test
    void storedSegmentKeepsFlagsAndGeometry() {
        new Neo4jGraphWriter(driver).replaceGraph(graph);
        try (var session = driver.session()) {
            var rec = session.run(
                    "MATCH (a:Junction)-[s:SEGMENT {seg_id: $id}]->(b:Junction) RETURN a.osm_id AS a, b.osm_id AS b, s.bike_oneway AS ow, s.foot AS foot, s.bike AS bike, size(s.geometry) AS g, s.length_m AS len",
                    Values.parameters("id", "109:0")).single();
            assertThat(rec.get("a").asLong()).isEqualTo(18);
            assertThat(rec.get("b").asLong()).isEqualTo(17);
            assertThat(rec.get("ow").asBoolean()).isTrue();
            assertThat(rec.get("g").asInt()).isEqualTo(4);
            assertThat(rec.get("len").asDouble()).isGreaterThan(100.0);
        }
    }

    @Test
    void nearestJunctionQueryUsesPointData() {
        new Neo4jGraphWriter(driver).replaceGraph(graph);
        try (var session = driver.session()) {
            long nearest = session.run(
                    "MATCH (j:Junction) RETURN j.osm_id AS id ORDER BY point.distance(j.location, point({latitude: 54.3501, longitude: 18.6502})) LIMIT 1")
                    .single().get("id").asLong();
            assertThat(nearest).isEqualTo(1);
        }
    }
}
