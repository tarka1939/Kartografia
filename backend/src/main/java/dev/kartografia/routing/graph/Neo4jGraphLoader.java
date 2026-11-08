package dev.kartografia.routing.graph;

import dev.kartografia.routing.importer.ImportedGraph;
import dev.kartografia.routing.importer.Junction;
import dev.kartografia.routing.importer.Segment;
import java.util.ArrayList;
import java.util.List;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Record;
import org.neo4j.driver.Session;
import org.neo4j.driver.Value;
import org.springframework.stereotype.Component;

/**
 * Reads the graph written by {@code Neo4jGraphWriter} back into memory. Both scans are ordered, so the result (and with it the
 * arc numbering and the tie-breaking between equal-cost routes) is the same after every restart.
 */
@Component
public class Neo4jGraphLoader {

    private final Driver driver;

    public Neo4jGraphLoader(Driver driver) {
        this.driver = driver;
    }

    public ImportedGraph load() {
        try (Session session = driver.session()) {
            List<Junction> junctions = new ArrayList<>();
            session.run("MATCH (j:Junction) RETURN j.osm_id AS id, j.lat AS lat, j.lon AS lon ORDER BY id")
                    .forEachRemaining(r -> junctions.add(new Junction(r.get("id").asLong(), r.get("lat").asDouble(), r.get("lon").asDouble())));

            List<Segment> segments = new ArrayList<>();
            session.run("MATCH (a:Junction)-[s:SEGMENT]->(b:Junction) "
                            + "RETURN s.seg_id AS seg_id, s.osm_way_id AS way, a.osm_id AS from, b.osm_id AS to, "
                            + "s.highway AS highway, s.surface AS surface, s.oneway AS oneway, s.foot AS foot, s.bike AS bike, "
                            + "s.bike_oneway AS bike_oneway, s.length_m AS length_m, s.geometry AS geometry ORDER BY seg_id")
                    .forEachRemaining(r -> segments.add(toSegment(r)));
            return new ImportedGraph(junctions, segments);
        }
    }

    private static Segment toSegment(Record r) {
        List<Double> g = r.get("geometry").asList(Value::asDouble);
        double[] geometry = new double[g.size()];
        for (int i = 0; i < geometry.length; i++) geometry[i] = g.get(i);
        return new Segment(r.get("seg_id").asString(), r.get("way").asLong(), r.get("from").asLong(), r.get("to").asLong(),
                text(r.get("highway")), text(r.get("surface")), text(r.get("oneway")), r.get("foot").asBoolean(),
                r.get("bike").asBoolean(), r.get("bike_oneway").asBoolean(), r.get("length_m").asDouble(), geometry);
    }

    /** Neo4j does not store null properties, so a missing tag comes back as a null value. */
    private static String text(Value v) {
        return v.isNull() ? null : v.asString();
    }
}
