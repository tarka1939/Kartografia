package dev.kartografia.routing.bench;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import dev.kartografia.routing.algo.AStar;
import dev.kartografia.routing.algo.BidirectionalAStar;
import dev.kartografia.routing.algo.Dijkstra;
import dev.kartografia.routing.algo.PathResult;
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
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.neo4j.driver.Driver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Runs the whole benchmark when started with {@code --bench.run=true} (use {@code bash bench/run.sh}). It loads the graph from Neo4j,
 * measures every profile, writes {@code bench/results/<profile>/} and rewrites the marked block of both READMEs. GraphHopper is
 * included unless {@code --bench.graphhopper=false}.
 */
@Component
@ConditionalOnProperty(name = "bench.run", havingValue = "true")
public class BenchmarkApplicationRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(BenchmarkApplicationRunner.class);

    static final List<Bucket> BUCKETS = List.of(
            new Bucket("short 1-3 km", 1_000, 3_000),
            new Bucket("medium 3-8 km", 3_000, 8_000),
            new Bucket("long 8-15 km", 8_000, 15_000));

    private record ProfileRun(BenchmarkResult result, Comparison comparison) {
    }

    private final Neo4jGraphLoader loader;
    private final GraphStore store;
    private final Driver driver;
    private final long seed;
    private final int pairsPerBucket;
    private final int warmup;
    private final int repeats;
    private final Path root;
    private final Path outDir;
    private final boolean useGraphHopper;
    private final String graphHopperOsm;

    public BenchmarkApplicationRunner(Neo4jGraphLoader loader, GraphStore store, Driver driver,
                                      @Value("${bench.seed:42}") long seed,
                                      @Value("${bench.pairs-per-bucket:100}") int pairsPerBucket,
                                      @Value("${bench.warmup:3}") int warmup,
                                      @Value("${bench.repeats:5}") int repeats,
                                      @Value("${bench.root:.}") String root,
                                      @Value("${bench.out:bench/results}") String out,
                                      @Value("${bench.graphhopper:true}") boolean useGraphHopper,
                                      @Value("${bench.graphhopper-osm:}") String graphHopperOsm) {
        this.loader = loader;
        this.store = store;
        this.driver = driver;
        this.seed = seed;
        this.pairsPerBucket = pairsPerBucket;
        this.warmup = warmup;
        this.repeats = repeats;
        this.root = Path.of(root);
        this.outDir = this.root.resolve(out);
        this.useGraphHopper = useGraphHopper;
        this.graphHopperOsm = graphHopperOsm;
    }

    @Override
    public void run(String... args) throws IOException {
        store.load(loader.load());
        RunInfo info = new RunInfo(seed, pairsPerBucket, Environment.capture());
        log.info("Benchmark: seed {}, {} pairs per bucket, {} warm-up and {} measured passes, {}", seed, pairsPerBucket, warmup, repeats,
                info.environment());

        List<BenchmarkResult> results = new ArrayList<>();
        List<Comparison> comparisons = new ArrayList<>();
        try (GraphHopperEngines gh = useGraphHopper ? openGraphHopper() : null) {
            for (Profile profile : Profile.values()) {
                ProfileRun run = benchmark(profile, info, gh);
                results.add(run.result());
                if (run.comparison() != null) comparisons.add(run.comparison());
            }
        }
        updateReadme(root.resolve("README.md"), ReportWriter.readmeBlock(results, comparisons, info, Lang.EN));
        updateReadme(root.resolve("README.pl.md"), ReportWriter.readmeBlock(results, comparisons, info, Lang.PL));
        log.info("Benchmark finished; results in {}", outDir.toAbsolutePath());
    }

    private GraphHopperEngines openGraphHopper() throws IOException {
        Path osm;
        if (!graphHopperOsm.isBlank()) {
            osm = Path.of(graphHopperOsm);
        } else {
            try (Stream<Path> files = Files.list(root.resolve("data"))) {
                osm = files.filter(p -> p.getFileName().toString().endsWith(".osm.pbf"))
                        .max(Comparator.comparing(p -> p.getFileName().toString()))
                        .orElseThrow(() -> new IllegalStateException("No .osm.pbf in " + root.resolve("data") + "; pass --bench.graphhopper-osm"));
            }
        }
        Path cache = root.resolve("data").resolve("gh-cache");
        log.info("GraphHopper: importing or loading {} (cache {})", osm, cache);
        GraphHopperEngines gh = GraphHopperEngines.create(osm, cache);
        log.info("GraphHopper ready after {} ms (a full import and preparation the first time, a cache load afterwards)", gh.importMillis());
        return gh;
    }

    private ProfileRun benchmark(Profile profile, RunInfo info, GraphHopperEngines gh) throws IOException {
        String label = profile.name().toLowerCase(Locale.ROOT);
        GraphStore.ProfileGraph pg = store.profile(profile);
        RoutingGraph graph = pg.graph();
        int largest = StronglyConnectedComponents.largestId(pg.componentIds());
        int[] candidates = IntStream.range(0, graph.nodeCount()).filter(n -> pg.componentIds()[n] == largest).toArray();
        List<Pair> pairs = PairSampler.sample(graph, candidates, seed, BUCKETS, pairsPerBucket);
        log.info("{}: {} pairs sampled from {} nodes of the largest component", label, pairs.size(), candidates.length);

        Heuristic h = Heuristic.haversine(profile);
        try (GdsEngine gds = GdsEngine.create(driver, graph, label)) {
            List<Engine> engines = new ArrayList<>(List.of(
                    new OwnEngine(new Dijkstra(), graph),
                    new OwnEngine(new AStar(h), graph),
                    new OwnEngine(new BidirectionalAStar(h), graph),
                    gds));
            GraphHopperEngine flexible = null;
            if (gh != null) {
                flexible = gh.flexible(graph, label);
                engines.add(flexible);
                engines.add(gh.contractionHierarchies(graph, label));
            }
            engines.add(new ServiceEngine(new RouteService(store, 500), graph, label));
            engines.add(gds.roundTrip());
            engines.add(new SnapEngine(pg.snapper(), graph));

            BenchmarkResult result = new BenchmarkRunner(warmup, repeats).run(label, engines, pairs, BUCKETS);

            Comparison comparison = flexible == null ? null : compare(label, graph, h, pairs, flexible);
            Path dir = Files.createDirectories(outDir.resolve(label));
            Files.writeString(dir.resolve("results.json"), ReportWriter.json(result, info), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("results.md"), ReportWriter.markdown(result, Lang.EN), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("chart.svg"), ReportWriter.svg(result), StandardCharsets.UTF_8);
            log.info("\n{}", ReportWriter.markdown(result, Lang.EN));
            if (comparison != null) {
                Files.writeString(dir.resolve("comparison.md"), ReportWriter.comparisonMarkdown(List.of(comparison), Lang.EN), StandardCharsets.UTF_8);
                Files.writeString(dir.resolve("comparison.json"),
                        new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT).writeValueAsString(comparison), StandardCharsets.UTF_8);
                log.info("\n{}", ReportWriter.comparisonMarkdown(List.of(comparison), Lang.EN));
            }
            return new ProfileRun(result, comparison);
        }
    }

    /** Distance and time of our A* route against GraphHopper's for every pair (one untimed pass). */
    private static Comparison compare(String label, RoutingGraph graph, Heuristic h, List<Pair> pairs, GraphHopperEngine gh) {
        AStar astar = new AStar(h);
        RouteMetrics[] ours = new RouteMetrics[pairs.size()];
        RouteMetrics[] theirs = new RouteMetrics[pairs.size()];
        for (int i = 0; i < pairs.size(); i++) {
            Pair p = pairs.get(i);
            PathResult r = astar.find(graph, p.source(), p.target());
            double meters = 0;
            for (int arc : r.arcs()) meters += graph.lengthM(arc);
            ours[i] = new RouteMetrics(r.found(), meters, r.cost());
            theirs[i] = gh.metrics(p);
        }
        return RouteComparison.compute(label, gh.name(), BUCKETS, pairs, ours, theirs);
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
