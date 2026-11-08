# ADR-0004: Serving routes (loading, snapping, components, API contract)

Status: accepted (F3). Builds on ADR-0002 (graph in Neo4j) and ADR-0003 (CSR graph, algorithms, cost).

## Decisions

### 1. Load the graph from Neo4j into memory at startup
Two Cypher scans (junctions, segments) rebuild an `ImportedGraph`, then `RoutingGraph.from(imported, profile)` builds one CSR graph per
profile. The loader and the importer tests therefore share the same arc-building and cost code. Neo4j stays the source of truth (import,
GDS oracle, benchmark); requests never touch the database.
Rejected: querying Neo4j per request. It is orders of magnitude slower and would measure the database driver, not our algorithms.
Consequence: the API needs a running Neo4j with an imported graph at startup. If loading fails, the server still starts and answers
`503 GRAPH_NOT_READY`; fix the cause and restart. Segments are read `ORDER BY seg_id`, so the arc order, and with it tie-breaking
between equal-cost routes, is the same after every restart.

### 2. Snap clicked points in memory, brute force
For each request the nearest routable junction is found by scanning the junctions of the allowed set (see 3) with an equirectangular
distance (cheap), then the winner's distance is recomputed with haversine. About 160 k junctions means about a millisecond; the cost
is measured in F5, and a grid index is the planned upgrade only if the measurement says so.
Rejected for now: the Neo4j POINT index. It works (tested in F1) but costs a database round trip per click and cannot filter by component
without extra data. The index stays in the schema for the benchmark and for ad-hoc queries.
A click farther than `routing.max-snap-distance-m` (default 500 m) from the nearest allowed junction is rejected, not silently
moved across the city.

### 3. Snap only to the largest strongly connected component
Private areas, dead-end one-way streets and pieces cut by the bounding box form small islands. A click on an island would produce a
confusing "no route". For each profile we compute strongly connected components (iterative Tarjan; strongly, because bike one-ways
make reachability asymmetric) and snap only to the largest one. Any two snapped points are then mutually reachable, so `NO_ROUTE`
cannot happen in normal operation; it is still implemented (`404`) as a defensive answer.
Trade-off: a click on an island snaps to the main network, and the response reports the snap distance. The user is not told "you
clicked on an island". The size of the discarded part is reported by `/api/meta` so it is visible, not hidden.

### 4. API contract
- `GET /api/route?from=lat,lon&to=lat,lon&profile=foot|bike&algo=dijkstra|astar|bidirectional-astar` (defaults `bike`, `astar`).
- Success: a GeoJSON `Feature` with a `LineString` (coordinates are `[lon, lat]`, as GeoJSON requires) and statistics in `properties`:
  `distanceM`, `durationS` (the path cost), `settledNodes`, `computeMs` (search only), `start`/`end` (snapped point and snap distance).
  The line begins and ends at the snapped junctions, not at the clicked points.
- Error: JSON `{status, code, message}`. `code` is stable and is what the bilingual frontend translates; `message` is English for
  logs and API users. Codes: `MISSING_PARAMETER`, `INVALID_COORDINATES`, `INVALID_PROFILE`, `INVALID_ALGORITHM` (400),
  `START_OUT_OF_COVERAGE`, `END_OUT_OF_COVERAGE` (422), `NO_ROUTE` (404), `GRAPH_NOT_READY` (503).
- `GET /api/meta`: profiles, algorithms, graph bounds, per-profile node/arc counts and component sizes.
- OpenAPI 3 from springdoc 2.8.17: `/v3/api-docs`, UI at `/swagger-ui.html`.
- No CORS and no authentication: the Angular dev server uses a proxy (F4), and this is a local student project.

## What is not verified yet
Load time and memory on the real Gdańsk graph, snapping latency and the share of nodes outside the largest component are measured
in the F3 run on real data and recorded in the agent log. Nothing here was benchmarked against GraphHopper (F5).
