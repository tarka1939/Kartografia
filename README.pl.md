# Routing na grafie OSM

Routing rowerowy i pieszy na grafie OpenStreetMap Gdańska w Neo4j, z własnymi implementacjami Dijkstry, A* i
A* dwukierunkowego, porównanymi z Neo4j GDS i GraphHopperem. Wersja angielska: [README.md](README.md).

Status: F0 (szkielet), F1 (import), F2 (algorytmy), F3 (API) i F4 (frontend) zakończone; F5 (benchmark) przed nami. Zobacz `docs/pl/`.

## Uruchomienie
```bash
docker compose up -d --wait        # Neo4j 5 + GDS (przeglądarka: http://localhost:7474)
mvn -f backend verify              # budowanie i testy backendu
npm --prefix frontend ci && npm --prefix frontend run build && npm --prefix frontend test -- --watch=false
bash scripts/check-docs-parity.sh  # dokumentacja PL/EN ma te same pliki
```

### Import i serwowanie
Umieść wyciąg z Geofabrik (np. `pomorskie-latest.osm.pbf`) w `data/` (nie jest w repo), a potem jednorazowo zapisz go do Neo4j:
```bash
mvn -f backend spring-boot:run -Dspring-boot.run.arguments="--import.file=data/pomorskie.osm.pbf --import.bbox=54.27,18.40,54.45,18.95 --spring.main.web-application-type=none"
```
Uruchom API (przy starcie ładuje graf z Neo4j do pamięci):
```bash
mvn -f backend spring-boot:run
```

### API
Interaktywna dokumentacja: http://localhost:8080/swagger-ui.html (JSON OpenAPI pod `/v3/api-docs`). Projekt: [ADR-0004](docs/pl/adr/0004-serving-routes.md).
```bash
curl "http://localhost:8080/api/route?from=54.3559,18.6428&to=54.4106,18.5658&profile=bike&algo=astar"
curl "http://localhost:8080/api/meta"
```
`/api/route` zwraca GeoJSON `Feature` (`LineString` z pozycjami `[lon, lat]`) i statystyki: `distanceM`, `durationS`,
`settledNodes`, `computeMs` oraz przyciągnięty start i koniec. Parametry: `profile` to `foot` lub `bike` (domyślnie `bike`), `algo` to
`dijkstra`, `astar` lub `bidirectional-astar` (domyślnie `astar`). Błędy mają postać `{status, code, message}` ze stabilnym `code`
(`INVALID_COORDINATES`, `START_OUT_OF_COVERAGE`, `GRAPH_NOT_READY`, ...). Kliknięcia są przyciągane do najbliższego węzła największej
spójnej części sieci, najwyżej 500 m dalej (`routing.max-snap-distance-m`).

### Frontend
Przy działającym backendzie: `npm --prefix frontend start`, potem http://localhost:4200 (`/api` jest przekazywane na port 8080). Kliknij na mapie start i cel, wybierz profil i algorytm; przełącznik PL/EN w rogu. Projekt: [ADR-0005](docs/pl/adr/0005-frontend.md).

Dane map: © współtwórcy OpenStreetMap, ODbL.
