package dev.kartografia.routing.importer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Session;
import org.neo4j.driver.Values;
import org.springframework.stereotype.Component;

/** Writes an {@link ImportedGraph} to Neo4j. Reimport = clear everything, then load (idempotent). */
@Component
public class Neo4jGraphWriter {

    private static final int BATCH = 5000;

    private final Driver driver;

    public Neo4jGraphWriter(Driver driver) {
        this.driver = driver;
    }

    public ImportReport replaceGraph(ImportedGraph graph) {
        try (Session session = driver.session()) {
            createSchema(session);
            session.run("CALL { MATCH (j:Junction) DETACH DELETE j } IN TRANSACTIONS OF 10000 ROWS").consume();

            List<Map<String, Object>> rows = new ArrayList<>();
            for (Junction j : graph.junctions()) {
                Map<String, Object> r = new HashMap<>();
                r.put("osm_id", j.osmId());
                r.put("lat", j.lat());
                r.put("lon", j.lon());
                rows.add(r);
            }
            writeBatches(session, rows,
                    "UNWIND $rows AS r CREATE (:Junction {osm_id: r.osm_id, lat: r.lat, lon: r.lon, "
                            + "location: point({latitude: r.lat, longitude: r.lon})})");

            rows = new ArrayList<>();
            for (Segment s : graph.segments()) {
                Map<String, Object> r = new HashMap<>();
                r.put("seg_id", s.segId());
                r.put("osm_way_id", s.wayId());
                r.put("from", s.fromOsmId());
                r.put("to", s.toOsmId());
                r.put("highway", s.highway());
                r.put("surface", s.surface());
                r.put("oneway", s.oneway());
                r.put("foot", s.foot());
                r.put("bike", s.bike());
                r.put("bike_oneway", s.bikeOneWay());
                r.put("length_m", s.lengthM());
                List<Double> geometry = new ArrayList<>(s.geometry().length);
                for (double d : s.geometry()) geometry.add(d);
                r.put("geometry", geometry);
                rows.add(r);
            }
            writeBatches(session, rows,
                    "UNWIND $rows AS r "
                            + "MATCH (a:Junction {osm_id: r.from}) MATCH (b:Junction {osm_id: r.to}) "
                            + "CREATE (a)-[:SEGMENT {seg_id: r.seg_id, osm_way_id: r.osm_way_id, highway: r.highway, "
                            + "surface: r.surface, oneway: r.oneway, foot: r.foot, bike: r.bike, "
                            + "bike_oneway: r.bike_oneway, length_m: r.length_m, geometry: r.geometry}]->(b)");

            return report(session);
        }
    }

    public ImportReport report() {
        try (Session session = driver.session()) {
            return report(session);
        }
    }

    private static ImportReport report(Session session) {
        long junctions = session.run("MATCH (j:Junction) RETURN count(j) AS c").single().get("c").asLong();
        long segments = session.run("MATCH ()-[s:SEGMENT]->() RETURN count(s) AS c").single().get("c").asLong();
        return new ImportReport(junctions, segments);
    }

    private static void createSchema(Session session) {
        session.run("CREATE CONSTRAINT junction_osm_id IF NOT EXISTS FOR (j:Junction) REQUIRE j.osm_id IS UNIQUE").consume();
        session.run("CREATE POINT INDEX junction_location IF NOT EXISTS FOR (j:Junction) ON (j.location)").consume();
        session.run("CREATE INDEX segment_seg_id IF NOT EXISTS FOR ()-[s:SEGMENT]-() ON (s.seg_id)").consume();
    }

    private static void writeBatches(Session session, List<Map<String, Object>> rows, String cypher) {
        for (int from = 0; from < rows.size(); from += BATCH) {
            List<Map<String, Object>> batch = rows.subList(from, Math.min(rows.size(), from + BATCH));
            session.executeWrite(tx -> tx.run(cypher, Values.parameters("rows", batch)).consume());
        }
    }
}
