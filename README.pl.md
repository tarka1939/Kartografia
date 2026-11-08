# Routing na grafie OSM

Routing rowerowy i pieszy na grafie OpenStreetMap Gdańska w Neo4j, z własnymi implementacjami Dijkstry, A* i
A* dwukierunkowego, porównanymi z Neo4j GDS i GraphHopperem. Wersja angielska: [README.md](README.md).

Status: F0 (szkielet), F1 (import), F2 (algorytmy), F3 (API), F4 (frontend) i F5 etap A (benchmark własnych algorytmów i GDS) zakończone; porównanie z GraphHopperem przed nami. Zobacz `docs/pl/`.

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

## Benchmark
Generowany poleceniem `bash bench/run.sh` (wymaga grafu w Neo4j, zob. wyżej); blok poniżej jest przez to polecenie nadpisywany. Projekt i ograniczenia: [ADR-0006](docs/pl/adr/0006-benchmark.md).

<!-- bench:start -->
#### Profil: foot

Czas wyszukiwania jednego zapytania w ms, mediana / 95. percentyl po parach.

| Silnik | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 7.38 / 15.52 | 33.57 / 64.18 | 60.11 / 75.00 |
| astar | 1.75 / 3.71 | 7.55 / 17.79 | 22.86 / 48.18 |
| bidirectional-astar | 3.46 / 7.96 | 16.31 / 40.67 | 46.99 / 103.14 |
| gds-dijkstra | 12.98 / 21.34 | 42.58 / 79.26 | 71.98 / 92.36 |
| api-astar | 2.21 / 4.21 | 7.87 / 17.56 | 21.97 / 45.01 |
| gds-roundtrip | 3.84 / 4.16 | 3.86 / 4.26 | 3.81 / 4.33 |
| snap | 0.24 / 0.32 | 0.25 / 0.33 | 0.25 / 0.30 |

Odwiedzone węzły na zapytanie (mediana po parach); kreska oznacza, że silnik tego nie podaje.

| Silnik | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 16618 | 67690 | 120027 |
| astar | 2152 | 10767 | 30185 |
| bidirectional-astar | 4493 | 22203 | 56806 |
| gds-dijkstra | – | – | – |
| api-astar | 2152 | 10767 | 30185 |
| gds-roundtrip | – | – | – |
| snap | – | – | – |

![wykres foot](bench/results/foot/chart.svg)

#### Profil: bike

Czas wyszukiwania jednego zapytania w ms, mediana / 95. percentyl po parach.

| Silnik | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 3.66 / 8.10 | 15.91 / 28.31 | 31.75 / 43.56 |
| astar | 1.32 / 3.14 | 5.79 / 14.27 | 16.29 / 37.44 |
| bidirectional-astar | 3.30 / 8.79 | 15.86 / 36.11 | 41.86 / 83.31 |
| gds-dijkstra | 8.82 / 13.61 | 22.00 / 37.24 | 41.06 / 55.14 |
| api-astar | 1.86 / 3.98 | 6.90 / 15.83 | 16.84 / 37.06 |
| gds-roundtrip | 3.75 / 4.42 | 3.64 / 4.16 | 3.74 / 4.20 |
| snap | 0.16 / 0.22 | 0.16 / 0.21 | 0.16 / 0.21 |

Odwiedzone węzły na zapytanie (mediana po parach); kreska oznacza, że silnik tego nie podaje.

| Silnik | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 8752 | 33651 | 67852 |
| astar | 2218 | 10433 | 27357 |
| bidirectional-astar | 3969 | 22839 | 59277 |
| gds-dijkstra | – | – | – |
| api-astar | 2218 | 10433 | 27357 |
| gds-roundtrip | – | – | – |
| snap | – | – | – |

![wykres bike](bench/results/bike/chart.svg)

Zmierzono na: AMD Ryzen 7 8845HS w/ Radeon 780M Graphics, 16 cores, 31 GB RAM, Windows 11 10.0 (amd64), OpenJDK 64-Bit Server VM 25.0.4, max heap 2048 MB, 2026-11-08. seed 42, 100 par na przedział, 3 przebiegów rozgrzewki, 5 przebiegów pomiarowych.

Metoda i zastrzeżenia: [ADR-0006](docs/pl/adr/0006-benchmark.md).
<!-- bench:end -->

Dane map: © współtwórcy OpenStreetMap, ODbL.
