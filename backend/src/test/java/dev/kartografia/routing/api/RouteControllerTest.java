package dev.kartografia.routing.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.kartografia.routing.MiniGraph;
import dev.kartografia.routing.graph.GraphStore;
import dev.kartografia.routing.graph.Geo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** HTTP-level tests on mini.osm. No Neo4j: the graph store is filled directly and startup preloading is switched off. */
@SpringBootTest(properties = "routing.preload=false")
@AutoConfigureMockMvc
class RouteControllerTest {

    @Autowired MockMvc mvc;
    @Autowired GraphStore store;
    @Autowired ObjectMapper json;

    @BeforeEach
    void loadGraph() {
        store.load(MiniGraph.build());
    }

    private String route(String query) throws Exception {
        return mvc.perform(get("/api/route?" + query)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void bikeRouteIsAGeoJsonFeatureWithStatistics() throws Exception {
        // Node 1 to node 26: 1-2 (way 100), 2-6 (way 101), 6-20 (cycleway), 20-25 (way 112), 25-26 (way 114). All straight lines.
        JsonNode f = json.readTree(route("from=54.350,18.650&to=54.351,18.654&profile=bike&algo=astar"));

        assertThat(f.get("type").asText()).isEqualTo("Feature");
        assertThat(f.at("/geometry/type").asText()).isEqualTo("LineString");
        JsonNode coords = f.at("/geometry/coordinates");
        assertThat(coords).hasSize(6);
        assertThat(coords.get(0).get(0).asDouble()).isEqualTo(18.650); // longitude first
        assertThat(coords.get(0).get(1).asDouble()).isEqualTo(54.350);

        double expected = 0;
        for (int i = 1; i < coords.size(); i++)
            expected += Geo.haversineMeters(coords.get(i - 1).get(1).asDouble(), coords.get(i - 1).get(0).asDouble(),
                    coords.get(i).get(1).asDouble(), coords.get(i).get(0).asDouble());
        JsonNode p = f.get("properties");
        assertThat(p.get("distanceM").asDouble()).isEqualTo(expected, org.assertj.core.api.Assertions.within(0.01));
        // The bike profile never exceeds 18 km/h = 5 m/s, so the duration cannot be below distance / 5.
        assertThat(p.get("durationS").asDouble()).isGreaterThanOrEqualTo(p.get("distanceM").asDouble() / 5.0);
        assertThat(p.get("profile").asText()).isEqualTo("bike");
        assertThat(p.get("algorithm").asText()).isEqualTo("astar");
        assertThat(p.get("settledNodes").asInt()).isPositive();
        assertThat(p.get("computeMs").asDouble()).isGreaterThanOrEqualTo(0);
        assertThat(p.at("/start/snapDistanceM").asDouble()).isEqualTo(0.0, org.assertj.core.api.Assertions.within(0.01));
        assertThat(p.at("/end/lat").asDouble()).isEqualTo(54.351);
    }

    @Test
    void allAlgorithmsAgreeOnDistanceAndDuration() throws Exception {
        JsonNode first = null;
        for (String algo : new String[] {"dijkstra", "astar", "bidirectional-astar"}) {
            JsonNode p = json.readTree(route("from=54.350,18.650&to=54.351,18.654&profile=bike&algo=" + algo)).get("properties");
            if (first == null) first = p;
            assertThat(p.get("distanceM").asDouble()).isEqualTo(first.get("distanceM").asDouble(),
                    org.assertj.core.api.Assertions.within(1e-6));
            assertThat(p.get("durationS").asDouble()).isEqualTo(first.get("durationS").asDouble(),
                    org.assertj.core.api.Assertions.within(1e-6));
        }
    }

    @Test
    void profileAndAlgorithmAreOptionalAndCaseInsensitive() throws Exception {
        JsonNode defaults = json.readTree(route("from=54.350,18.650&to=54.349,18.651")).get("properties");
        assertThat(defaults.get("profile").asText()).isEqualTo("bike");
        assertThat(defaults.get("algorithm").asText()).isEqualTo("astar");
        JsonNode upper = json.readTree(route("from=54.350,18.650&to=54.349,18.651&profile=FOOT&algo=Dijkstra")).get("properties");
        assertThat(upper.get("profile").asText()).isEqualTo("foot");
        assertThat(upper.get("algorithm").asText()).isEqualTo("dijkstra");
    }

    @Test
    void sameStartAndEndGivesZeroLengthRoute() throws Exception {
        JsonNode f = json.readTree(route("from=54.350,18.650&to=54.350,18.650"));
        assertThat(f.at("/geometry/coordinates")).hasSize(2);
        assertThat(f.at("/properties/distanceM").asDouble()).isZero();
    }

    @Test
    void bikeAndFootDifferWhereTheNetworkDiffers() throws Exception {
        // From node 8 area to node 18: pedestrians can walk 8-16-17-18 (footway and steps), bikes cannot use those ways.
        JsonNode foot = json.readTree(route("from=54.350,18.655&to=54.347,18.655&profile=foot")).get("properties");
        assertThat(foot.get("distanceM").asDouble()).isGreaterThan(300.0);
        JsonNode bike = json.readTree(route("from=54.350,18.655&to=54.347,18.655&profile=bike")).get("properties");
        // Node 8 is outside the bike main component (only reachable via the one-way 4->7), so the bike start is moved to the
        // main network, about 130 m away. Pedestrians start exactly on node 8.
        assertThat(foot.at("/start/snapDistanceM").asDouble()).isLessThan(1.0);
        assertThat(bike.at("/start/snapDistanceM").asDouble()).isGreaterThan(50.0);
    }

    @Test
    void invalidInputUsesStableErrorCodes() throws Exception {
        expectError("to=54.35,18.65", 400, "MISSING_PARAMETER");
        expectError("from=54.35,18.65", 400, "MISSING_PARAMETER");
        expectError("from=abc&to=54.35,18.65", 400, "INVALID_COORDINATES");
        expectError("from=54.35&to=54.35,18.65", 400, "INVALID_COORDINATES");
        expectError("from=91,18&to=54.35,18.65", 400, "INVALID_COORDINATES");
        expectError("from=54.35,181&to=54.35,18.65", 400, "INVALID_COORDINATES");
        expectError("from=NaN,18&to=54.35,18.65", 400, "INVALID_COORDINATES");
        expectError("from=54.35,18.65&to=54.35,18.65&profile=car", 400, "INVALID_PROFILE");
        expectError("from=54.35,18.65&to=54.35,18.65&algo=bfs", 400, "INVALID_ALGORITHM");
    }

    @Test
    void pointsFarFromTheNetworkAreOutOfCoverage() throws Exception {
        expectError("from=54.40,18.65&to=54.350,18.650", 422, "START_OUT_OF_COVERAGE");
        expectError("from=54.350,18.650&to=54.40,18.65", 422, "END_OUT_OF_COVERAGE");
    }

    @Test
    void errorsAreJsonWithoutStackTraces() throws Exception {
        mvc.perform(get("/api/route?from=abc&to=1,1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("INVALID_COORDINATES"))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void notReadyBeforeTheGraphIsLoaded() throws Exception {
        store.unload();
        expectError("from=54.350,18.650&to=54.349,18.651", 503, "GRAPH_NOT_READY");
        mvc.perform(get("/api/meta")).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("GRAPH_NOT_READY"));
    }

    @Test
    void metaDescribesTheGraph() throws Exception {
        mvc.perform(get("/api/meta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profiles[0]").value("foot"))
                .andExpect(jsonPath("$.profiles[1]").value("bike"))
                .andExpect(jsonPath("$.algorithms[2]").value("bidirectional-astar"))
                .andExpect(jsonPath("$.maxSnapDistanceM").value(500.0))
                .andExpect(jsonPath("$.bounds.minLat").value(54.347))
                .andExpect(jsonPath("$.graphs.bike.nodes").value(18))
                .andExpect(jsonPath("$.graphs.bike.largestComponentNodes").value(8))
                .andExpect(jsonPath("$.graphs.foot.largestComponentNodes").value(13));
    }

    @Test
    void openApiDescribesBothEndpoints() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/route']").exists())
                .andExpect(jsonPath("$.paths['/api/meta']").exists())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(containsString("INVALID_PROFILE")));
    }

    private void expectError(String query, int httpStatus, String code) throws Exception {
        mvc.perform(get("/api/route?" + query))
                .andExpect(status().is(httpStatus))
                .andExpect(jsonPath("$.code").value(code));
    }
}
