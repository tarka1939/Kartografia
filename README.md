# OSM Graph Routing

Bike and foot routing on an OpenStreetMap graph of Gdańsk stored in Neo4j, with custom Dijkstra, A* and
bidirectional A* implementations compared against Neo4j GDS and GraphHopper. Polish version: [README.pl.md](README.pl.md).

Status: F0 (skeleton), F1 (import), F2 (algorithms), F3 (API) and F4 (frontend) done; F5 (benchmark) pending. See `docs/en/`.

## Run
```bash
docker compose up -d --wait        # Neo4j 5 + GDS (browser: http://localhost:7474)
mvn -f backend verify              # backend build + tests
npm --prefix frontend ci && npm --prefix frontend run build && npm --prefix frontend test -- --watch=false
bash scripts/check-docs-parity.sh  # PL/EN docs have the same files
```

### Import and serve
Put a Geofabrik extract (for example `pomorskie-latest.osm.pbf`) in `data/` (not committed), then write it to Neo4j once:
```bash
mvn -f backend spring-boot:run -Dspring-boot.run.arguments="--import.file=data/pomorskie.osm.pbf --import.bbox=54.27,18.40,54.45,18.95 --spring.main.web-application-type=none"
```
Start the API (it loads the graph from Neo4j into memory at startup):
```bash
mvn -f backend spring-boot:run
```

### API
Interactive docs: http://localhost:8080/swagger-ui.html (OpenAPI JSON at `/v3/api-docs`). Design: [ADR-0004](docs/en/adr/0004-serving-routes.md).
```bash
curl "http://localhost:8080/api/route?from=54.3559,18.6428&to=54.4106,18.5658&profile=bike&algo=astar"
curl "http://localhost:8080/api/meta"
```
`/api/route` returns a GeoJSON `Feature` (a `LineString` with `[lon, lat]` positions) and statistics: `distanceM`, `durationS`,
`settledNodes`, `computeMs`, and the snapped start and end. Parameters: `profile` is `foot` or `bike` (default `bike`), `algo` is
`dijkstra`, `astar` or `bidirectional-astar` (default `astar`). Errors are `{status, code, message}` with a stable `code`
(`INVALID_COORDINATES`, `START_OUT_OF_COVERAGE`, `GRAPH_NOT_READY`, ...). Clicks snap to the nearest junction of the largest
connected part of the network, at most 500 m away (`routing.max-snap-distance-m`).

### Frontend
With the backend running: `npm --prefix frontend start`, then open http://localhost:4200 (`/api` is proxied to port 8080). Click a start and a destination on the map, choose profile and algorithm; PL/EN switch in the corner. Design: [ADR-0005](docs/en/adr/0005-frontend.md).

Map data: © OpenStreetMap contributors, ODbL.
