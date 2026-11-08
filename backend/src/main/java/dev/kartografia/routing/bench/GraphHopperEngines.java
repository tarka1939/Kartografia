package dev.kartografia.routing.bench;

import com.graphhopper.GraphHopper;
import com.graphhopper.config.CHProfile;
import com.graphhopper.util.GHUtility;
import dev.kartografia.routing.graph.RoutingGraph;
import java.nio.file.Path;

/**
 * One in-process GraphHopper instance with its built-in foot and bike models, imported from an OSM file (XML or PBF) into a cache
 * directory, with contraction hierarchies prepared for both. It offers two engines per profile (ADR-0006): the flexible search on the
 * unprocessed graph and the contraction-hierarchy query. Delete the cache directory when the profiles or the OSM file change.
 */
public final class GraphHopperEngines implements AutoCloseable {

    /** The encoded values the built-in foot and bike models refer to. */
    private static final String ENCODED_VALUES = "foot_access, foot_priority, foot_average_speed, foot_road_access, "
            + "bike_access, bike_priority, bike_average_speed, bike_road_access, roundabout, average_slope, mtb_rating, hike_rating, "
            + "country, road_class";

    private final GraphHopper hopper;
    private final long importMillis;

    private GraphHopperEngines(GraphHopper hopper, long importMillis) {
        this.hopper = hopper;
        this.importMillis = importMillis;
    }

    public static GraphHopperEngines create(Path osmFile, Path cacheDir) {
        GraphHopper hopper = new GraphHopper();
        hopper.setOSMFile(osmFile.toString());
        hopper.setGraphHopperLocation(cacheDir.toString());
        hopper.setEncodedValuesString(ENCODED_VALUES);
        hopper.setProfiles(
                new com.graphhopper.config.Profile("foot").setCustomModel(GHUtility.loadCustomModelFromJar("foot.json")),
                new com.graphhopper.config.Profile("bike").setCustomModel(GHUtility.loadCustomModelFromJar("bike.json")));
        hopper.getCHPreparationHandler().setCHProfiles(new CHProfile("foot"), new CHProfile("bike"));
        long t0 = System.nanoTime();
        hopper.importOrLoad();
        return new GraphHopperEngines(hopper, (System.nanoTime() - t0) / 1_000_000);
    }

    /** Time {@code importOrLoad} took: a full import and preparation the first time, a load from the cache afterwards. */
    public long importMillis() {
        return importMillis;
    }

    public GraphHopperEngine flexible(RoutingGraph graph, String profile) {
        return new GraphHopperEngine(hopper, graph, profile, false);
    }

    public GraphHopperEngine contractionHierarchies(RoutingGraph graph, String profile) {
        return new GraphHopperEngine(hopper, graph, profile, true);
    }

    @Override
    public void close() {
        hopper.close();
    }
}
