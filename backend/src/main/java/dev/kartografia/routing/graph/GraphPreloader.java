package dev.kartografia.routing.graph;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Loads the graph from Neo4j when the application starts. The web server is already up by then, so requests that arrive during
 * the load get {@code 503 GRAPH_NOT_READY}. A failed load is logged and leaves the API in that state; fix the cause and restart.
 * Not run in import mode ({@code --import.file}), where the graph is being written, and switchable with
 * {@code routing.preload=false} (tests do that).
 */
@Component
@ConditionalOnProperty(name = "routing.preload", havingValue = "true", matchIfMissing = true)
public class GraphPreloader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(GraphPreloader.class);

    private final Neo4jGraphLoader loader;
    private final GraphStore store;
    private final Environment environment;

    public GraphPreloader(Neo4jGraphLoader loader, GraphStore store, Environment environment) {
        this.loader = loader;
        this.store = store;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (environment.containsProperty("import.file")) return;
        try {
            long t0 = System.nanoTime();
            var imported = loader.load();
            long t1 = System.nanoTime();
            store.load(imported);
            long t2 = System.nanoTime();
            Runtime rt = Runtime.getRuntime();
            log.info("Graph ready: {} junctions, {} segments; read from Neo4j in {} ms, built in {} ms; heap in use {} MB",
                    imported.junctions().size(), imported.segments().size(), (t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000,
                    (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024));
        } catch (Exception e) {
            log.error("Could not load the graph; /api/route will answer 503 until the application is restarted. "
                    + "Is Neo4j running and the graph imported? Cause: {}", e.toString());
        }
    }
}
