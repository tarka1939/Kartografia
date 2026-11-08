package dev.kartografia.routing.bench;

import dev.kartografia.routing.graph.RoutingGraph;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Record;
import org.neo4j.driver.Session;
import org.neo4j.driver.Values;

/**
 * Neo4j GDS Dijkstra on a projection of exactly our arcs and costs (ADR-0006). The charged time is the wall time of one Cypher call
 * over Bolt: round trip, two node look-ups and the search. {@link #roundTrip()} measures the same call without the search.
 */
public final class GdsEngine implements Engine, AutoCloseable {

    private static final String LOOKUP = "MATCH (a:Junction {osm_id: $s}), (b:Junction {osm_id: $t}) ";

    private final Driver driver;
    private final RoutingGraph graph;
    private final String projection;
    private final Session session;

    private GdsEngine(Driver driver, RoutingGraph graph, String projection) {
        this.driver = driver;
        this.graph = graph;
        this.projection = projection;
        this.session = driver.session();
    }

    public static String projectionName(String label) {
        return "bench_" + label;
    }

    /** Projects the arcs of {@code graph} into GDS under a name derived from {@code label}; the caller closes the engine to drop it. */
    public static GdsEngine create(Driver driver, RoutingGraph graph, String label) {
        String name = projectionName(label);
        try (Session s = driver.session()) {
            s.run("CALL gds.graph.drop($name, false)", Values.parameters("name", name)).consume();
            List<Map<String, Object>> rows = new ArrayList<>(graph.arcCount());
            for (int arc = 0; arc < graph.arcCount(); arc++) {
                Map<String, Object> row = new HashMap<>();
                row.put("from", graph.osmId(graph.tail(arc)));
                row.put("to", graph.osmId(graph.head(arc)));
                row.put("cost", graph.cost(arc));
                rows.add(row);
            }
            s.run("UNWIND $rows AS r MATCH (a:Junction {osm_id: r.from}), (b:Junction {osm_id: r.to}) "
                            + "WITH gds.graph.project($name, a, b, {relationshipProperties: {cost: r.cost}}) AS g RETURN g.graphName",
                    Values.parameters("rows", rows, "name", name)).consume();
        }
        return new GdsEngine(driver, graph, name);
    }

    @Override
    public String name() {
        return "gds-dijkstra";
    }

    @Override
    public Outcome route(Pair pair) {
        long t0 = System.nanoTime();
        List<Record> rows = session.run(LOOKUP + "CALL gds.shortestPath.dijkstra.stream($name, "
                        + "{sourceNode: a, targetNode: b, relationshipWeightProperty: 'cost'}) YIELD totalCost RETURN totalCost",
                params(pair)).list();
        long nanos = System.nanoTime() - t0;
        return rows.isEmpty()
                ? new Outcome(false, Double.POSITIVE_INFINITY, nanos, -1)
                : new Outcome(true, rows.get(0).get("totalCost").asDouble(), nanos, -1);
    }

    /** The same call shape without the search: what a GDS query costs before any routing happens. Not a routing engine. */
    public Engine roundTrip() {
        return new Engine() {
            @Override
            public String name() {
                return "gds-roundtrip";
            }

            @Override
            public Outcome route(Pair pair) {
                long t0 = System.nanoTime();
                session.run(LOOKUP + "RETURN a.osm_id + b.osm_id AS x", params(pair)).consume();
                return new Outcome(true, Double.NaN, System.nanoTime() - t0, -1);
            }

            @Override
            public boolean comparable() {
                return false;
            }
        };
    }

    private org.neo4j.driver.Value params(Pair pair) {
        return Values.parameters("s", graph.osmId(pair.source()), "t", graph.osmId(pair.target()), "name", projection);
    }

    @Override
    public void close() {
        try {
            session.close();
        } finally {
            try (Session s = driver.session()) {
                s.run("CALL gds.graph.drop($name, false)", Values.parameters("name", projection)).consume();
            }
        }
    }
}
