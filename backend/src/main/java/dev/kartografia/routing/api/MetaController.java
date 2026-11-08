package dev.kartografia.routing.api;

import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.graph.GraphStore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Routing")
public class MetaController {

    public record GraphInfo(
            @Schema(description = "Junctions in the graph") int nodes,
            @Schema(description = "Directed arcs available to this profile") int arcs,
            @Schema(description = "Junctions in the largest strongly connected component: the only ones clicks snap to")
            int largestComponentNodes) {
    }

    public record Meta(List<String> profiles, List<String> algorithms, GraphStore.Bounds bounds, double maxSnapDistanceM,
                       Map<String, GraphInfo> graphs) {
    }

    private final GraphStore store;
    private final RouteService service;

    public MetaController(GraphStore store, RouteService service) {
        this.store = store;
        this.service = service;
    }

    @GetMapping("/meta")
    @Operation(summary = "What the server can do and how big the loaded graph is",
            description = "Answers 503 GRAPH_NOT_READY until the graph is loaded.")
    public Meta meta() {
        if (!store.isReady()) throw ApiException.graphNotReady();
        Map<String, GraphInfo> graphs = new LinkedHashMap<>();
        for (Profile p : Profile.values()) {
            GraphStore.ProfileGraph pg = store.profile(p);
            graphs.put(p.name().toLowerCase(Locale.ROOT),
                    new GraphInfo(pg.graph().nodeCount(), pg.graph().arcCount(), pg.largestComponentSize()));
        }
        List<String> profiles = java.util.Arrays.stream(Profile.values()).map(p -> p.name().toLowerCase(Locale.ROOT)).toList();
        return new Meta(profiles, RouteService.ALGORITHMS, store.bounds(), service.maxSnapDistanceM(), graphs);
    }
}
