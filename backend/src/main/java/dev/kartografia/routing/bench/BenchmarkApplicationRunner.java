package dev.kartografia.routing.bench;

import dev.kartografia.routing.algo.AStar;
import dev.kartografia.routing.algo.BidirectionalAStar;
import dev.kartografia.routing.algo.Dijkstra;
import dev.kartografia.routing.api.RouteFeature;
import dev.kartografia.routing.api.RouteService;
import dev.kartografia.routing.cost.Heuristic;
import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.graph.GraphStore;
import dev.kartografia.routing.graph.Neo4jGraphLoader;
import dev.kartografia.routing.graph.NodeSnapper;
import dev.kartografia.routing.graph.RoutingGraph;
import dev.kartografia.routing.graph.StronglyConnectedComponents;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import org.neo4j.driver.Driver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Runs the whole benchmark when started with {@code --bench.run=true} (use {@code bash bench/run.sh}). It loads the graph from Neo4j,
 * measures every profile, writes {@code bench/results/<profile>/} and rewrites the marked block of both READMEs.
 */
@Component
@ConditionalOnProperty(name = "bench.run", havingValue = "true")
public class BenchmarkApplicationRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(BenchmarkApplicationRunner.class);

    static final List<Bucket> BUCKETS = List.of(
            new Bucket("short 1-3 km", 1_000, 3_000),
            new Bucket("medium 3-8 km", 3_000, 8_000),
            new Bucket("long 8-15 km", 8_000, 15_000));

    private final Neo4jGraphLoader loader;
    private final GraphStore store;
    private final Driver driver;
    private final long seed;
    private final int pairsPerBucket;
    private final int warmup;
    private final int repeats;
    private final Path root;
    private final Path outDir;

    public BenchmarkApplicationRunner(Neo4jGraphLoader loader, GraphStore store, Driver driver,
                                      @Value("${bench.seed:42}") long seed,
                                      @Value("${bench.pairs-per-bucket:100}") int pairsPerBucket,
                                      @Value("${bench.warmup:3}") int warmup,
                                      @Value("${bench.repeats:5}") int repeats,
                                      @Value("${bench.root:.}") String root,
                                      @Value("${bench.out:bench/results}") String out) {
        this.loader = loader;
        this.store = store;
        this.driver = driver;
        this.seed = seed;
        this.pairsPerBucket = pairsPerBucket;
        this.warmup = warmup;
        this.repeats = repeats;
        this.root = Path.of(root);
        this.outDir = this.root.resolve(out);
    }

    @Override
    public void run(String... args) throws IOException {
        store.load(loader.load());
        RunInfo info = new RunInfo(seed, pairsPerBucket, Environment.capture());
        log.info("Benchmark: seed {}, {} pairs per bucket, {} warm-up and {} measured passes, {}", seed, pairsPerBucket, warmup, repeats,
                info.environment());

        List<BenchmarkResult> results = new ArrayList<>();
        for (Profile profile : Profile.values()) {
            results.add(benchmark(profile, info));
        }
        updateReadme(root.resolve("README.md"), ReportWriter.readmeBlock(results, info, Lang.EN));
        updateReadme(root.resolve("README.pl.md"), ReportWriter.readmeBlock(results, info, Lang.PL));
        log.info("Benchmark finished; results in {}", outDir.toAbsolutePath());
    }

    private BenchmarkResult benchmark(Profile profile, RunInfo info) throws IOException {
        String label = profile.name().toLowerCase(Locale.ROOT);
        GraphStore.ProfileGraph pg = store.profile(profile);
        RoutingGraph graph = pg.graph();
        int largest = StronglyConnectedComponents.largestId(pg.componentIds());
        int[] candidates = IntStream.range(0, graph.nodeCount()).filter(n -> pg.componentIds()[n] == largest).toArray();
        List<Pair> pairs = PairSampler.sample(graph, candidates, seed, BUCKETS, pairsPerBucket);
        log.info("{}: {} pairs sampled from {} nodes of the largest component", label, pairs.size(), candidates.length);

        Heuristic h = Heuristic.haversine(profile);
        try (GdsEngine gds = GdsEngine.create(driver, graph, label)) {
            List<Engine> engines = List.of(
                    new OwnEngine(new Dijkstra(), graph),
                    new OwnEngine(new AStar(h), graph),
                    new OwnEngine(new BidirectionalAStar(h), graph),
                    gds,
                    new ServiceEngine(new RouteService(store, 500), graph, label),
                    gds.roundTrip(),
                    new SnapEngine(pg.snapper(), graph));
            BenchmarkResult result = new BenchmarkRunner(warmup, repeats).run(label, engines, pairs, BUCKETS);

            Path dir = Files.createDirectories(outDir.resolve(label));
            Files.writeString(dir.resolve("results.json"), ReportWriter.json(result, info), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("results.md"), ReportWriter.markdown(result, Lang.EN), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("chart.svg"), ReportWriter.svg(result), StandardCharsets.UTF_8);
            log.info("\n{}", ReportWriter.markdown(result, Lang.EN));
            return result;
        }
    }

    private static void updateReadme(Path readme, String block) throws IOException {
        String text = Files.readString(readme, StandardCharsets.UTF_8);
        Files.writeString(readme, ReadmeInjector.inject(text, block), StandardCharsets.UTF_8);
    }

    /** The whole API path in process: parse, snap both points, A*, assemble the GeoJSON. Charged: wall time of the call. */
    private static final class ServiceEngine implements Engine {
        private final RouteService service;
        private final RoutingGraph graph;
        private final String profile;

        ServiceEngine(RouteService service, RoutingGraph graph, String profile) {
            this.service = service;
            this.graph = graph;
            this.profile = profile;
        }

        @Override
        public String name() {
            return "api-astar";
        }

        @Override
        public Outcome route(Pair pair) {
            String from = coordinates(graph, pair.source());
            String to = coordinates(graph, pair.target());
            long t0 = System.nanoTime();
            RouteFeature f = service.route(from, to, profile, "astar");
            long nanos = System.nanoTime() - t0;
            return new Outcome(true, f.properties().durationS(), nanos, f.properties().settledNodes());
        }
    }

    /** Snapping alone: one nearest-node scan for the start point of the pair. */
    private static final class SnapEngine implements Engine {
        private final NodeSnapper snapper;
        private final RoutingGraph graph;

        SnapEngine(NodeSnapper snapper, RoutingGraph graph) {
            this.snapper = snapper;
            this.graph = graph;
        }

        @Override
        public String name() {
            return "snap";
        }

        @Override
        public Outcome route(Pair pair) {
            double lat = graph.lat(pair.source());
            double lon = graph.lon(pair.source());
            long t0 = System.nanoTime();
            NodeSnapper.Snap s = snapper.nearest(lat, lon);
            long nanos = System.nanoTime() - t0;
            return new Outcome(s != null, Double.NaN, nanos, -1);
        }

        @Override
        public boolean comparable() {
            return false;
        }
    }

    private static String coordinates(RoutingGraph graph, int node) {
        return String.format(Locale.ROOT, "%.7f,%.7f", graph.lat(node), graph.lon(node));
    }
}
