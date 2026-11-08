package dev.kartografia.routing.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Routing")
public class RouteController {

    private final RouteService service;

    public RouteController(RouteService service) {
        this.service = service;
    }

    @GetMapping("/route")
    @Operation(summary = "Shortest route between two points",
            description = "Snaps both points to the nearest junction of the largest connected part of the network for the "
                    + "profile, runs the chosen algorithm and returns a GeoJSON Feature with a LineString and statistics. "
                    + "Errors carry a stable `code`: MISSING_PARAMETER, INVALID_COORDINATES, INVALID_PROFILE, "
                    + "INVALID_ALGORITHM (400); START_OUT_OF_COVERAGE, END_OUT_OF_COVERAGE (422); NO_ROUTE (404); "
                    + "GRAPH_NOT_READY (503).")
    @ApiResponse(responseCode = "200", description = "The route")
    @ApiResponse(responseCode = "400", description = "Invalid input", content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "422", description = "A point is too far from the network",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "503", description = "The graph is not loaded",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public RouteFeature route(
            @Parameter(description = "Start as lat,lon", example = "54.3520,18.6466") @RequestParam String from,
            @Parameter(description = "End as lat,lon", example = "54.4100,18.5900") @RequestParam String to,
            @Parameter(description = "Travel profile", schema = @Schema(allowableValues = {"foot", "bike"}, defaultValue = "bike"))
            @RequestParam(required = false) String profile,
            @Parameter(description = "Search algorithm",
                    schema = @Schema(allowableValues = {"dijkstra", "astar", "bidirectional-astar"}, defaultValue = "astar"))
            @RequestParam(required = false) String algo) {
        return service.route(from, to, profile, algo);
    }
}
