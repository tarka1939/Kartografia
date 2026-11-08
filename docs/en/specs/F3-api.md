# F3 API: specification

Goal: an HTTP API that returns the shortest bike or foot route between two points as GeoJSON with statistics, using our own algorithms
on the in-memory graph. Decisions: ADR-0004.

## Scope
- Loader: Neo4j to `ImportedGraph` to one `RoutingGraph` per profile, held in a `GraphStore`.
- Strongly connected components per profile; snapping to the largest one.
- `GET /api/route`, `GET /api/meta`, error model with stable codes, OpenAPI.
- Out of scope: frontend (F4), benchmark (F5), turn restrictions, authentication, CORS.

## Acceptance criteria
1. The loader reproduces the imported graph: same junction ids, same segments (fields and geometry), same arcs per profile as the
   in-memory importer output (Testcontainers, `mini.osm`).
2. Strongly connected components: two nodes share a component iff each reaches the other (property test against brute-force
   reachability); the largest is found.
3. Snapping returns the nearest allowed junction and its distance; it never returns a junction outside the largest component.
4. `GET /api/route` returns a `Feature`/`LineString` in `[lon, lat]` order whose length equals the sum of the path segments, reversed
   arcs drawn in the right direction, joint points not duplicated.
5. All three algorithms return the same `distanceM`/`durationS` for the same request.
6. Invalid input is rejected with the codes of ADR-0004 and the right HTTP status; nothing returns a stack trace.
7. A point farther than the snap limit returns `START_OUT_OF_COVERAGE` or `END_OUT_OF_COVERAGE`.
8. Before the graph is loaded, `/api/route` and `/api/meta` return `503 GRAPH_NOT_READY`.
9. `/v3/api-docs` lists `/api/route` and `/api/meta`.
10. End to end on the real Gdańsk graph: a route is returned for a real start and end, three algorithms agree, load time, memory and
    request latency are recorded in the agent log.

## Definition of done
`mvn -f backend verify` is green; items 1 to 9 are covered by named tests; item 10 is a recorded manual run with `curl`.
