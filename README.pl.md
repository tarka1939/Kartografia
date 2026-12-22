# Routing na grafie OSM

Routing rowerowy i pieszy na grafie OpenStreetMap Gdańska w Neo4j, z własnymi implementacjami Dijkstry, A* i
A* dwukierunkowego, porównanymi z Neo4j GDS i GraphHopperem. Wersja angielska: [README.md](README.md).

## Jaki problem rozwiązuje
Wyznaczenie trasy to przeszukanie dużego grafu (dla Gdańska ponad 160 tysięcy skrzyżowań), gdy ktoś czeka na wynik. Ten projekt pokazuje, od
czego zależy szybkość takiego wyszukiwania. Zamienia dane OpenStreetMap w sieć rowerową i pieszą, wyznacza trasy
algorytmami napisanymi od zera i mierzy je na tych samych zapytaniach co dwa uznane silniki. Każdy algorytm można
wypróbować na mapie i zobaczyć, ile skrzyżowań musiał przeszukać.

Technologie: Java 21, Spring Boot, Neo4j i Angular.

Status: F0 (szkielet), F1 (import), F2 (algorytmy), F3 (API), F4 (frontend) i F5 (benchmark z GDS i GraphHopperem) zakończone. Zobacz `docs/pl/`.

![Trasa rowerowa w Gdańsku, A*, interfejs po polsku](docs/img/app-pl.jpg)

Trasa A* dla profilu rowerowego przez Gdańsk: 5,85 km, 7 808 odwiedzonych węzłów, 12,3 ms wyszukiwania. Mapa © współtwórcy OpenStreetMap.

## Uruchomienie
Potrzebne są Docker (w Windows: Docker Desktop), JDK 21+ z Mavenem i Node.js. Porty 8080 i 4200 muszą być wolne.

1. Sklonuj repozytorium: `git clone https://github.com/tarka1939/Kartografia.git`, potem `cd Kartografia`.
2. Uruchom Neo4j: `docker compose up -d --wait`.
3. [Zaimportuj mapę](#import-i-serwowanie). Robi się to raz.
4. W Windows dwukrotnie kliknij `start.cmd` w katalogu głównym repozytorium. Uruchamia Neo4j, API i frontend i otwiera
   http://localhost:4200. W innych systemach uruchom [API](#import-i-serwowanie) i [frontend](#frontend) ręcznie.

Budowanie i testy całości:
```bash
docker compose up -d --wait        # Neo4j 5 + GDS (przeglądarka: http://localhost:7474)
mvn -f backend verify              # budowanie i testy backendu
npm --prefix frontend ci && npm --prefix frontend run build && npm --prefix frontend test -- --watch=false
bash scripts/check-docs-parity.sh  # dokumentacja PL/EN ma te same pliki
```

### Import i serwowanie
Pobierz `pomorskie-latest.osm.pbf` z [Geofabrik](https://download.geofabrik.de/europe/poland/pomorskie.html) do `data/` w katalogu głównym repozytorium (nie jest w repo), a potem jednorazowo zapisz go do Neo4j. Ścieżka zaczyna się od `../`, bo Maven uruchamia backend z katalogu `backend/`:
```bash
mvn -f backend spring-boot:run -Dspring-boot.run.arguments="--import.file=../data/pomorskie-latest.osm.pbf --import.bbox=54.27,18.40,54.45,18.95 --spring.main.web-application-type=none"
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
| dijkstra | 4.78 / 9.85 | 20.80 / 39.01 | 37.69 / 47.00 |
| astar | 1.15 / 2.52 | 4.75 / 11.04 | 13.70 / 29.60 |
| bidirectional-astar | 2.57 / 5.33 | 11.73 / 27.29 | 32.45 / 67.89 |
| gds-dijkstra | 11.62 / 19.19 | 35.26 / 67.96 | 60.26 / 79.62 |
| graphhopper-flex | 7.14 / 14.67 | 31.80 / 68.48 | 70.26 / 126.61 |
| graphhopper-ch | 1.31 / 1.78 | 1.89 / 2.44 | 2.26 / 3.14 |
| api-astar | 1.47 / 2.77 | 5.19 / 11.42 | 14.12 / 29.97 |
| gds-roundtrip | 3.10 / 3.47 | 3.08 / 3.38 | 3.01 / 3.55 |
| snap | 0.15 / 0.20 | 0.15 / 0.22 | 0.15 / 0.19 |

Odwiedzone węzły na zapytanie (mediana po parach); kreska oznacza, że silnik tego nie podaje.

| Silnik | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 16618 | 67690 | 120027 |
| astar | 2152 | 10767 | 30185 |
| bidirectional-astar | 4493 | 22203 | 56806 |
| gds-dijkstra | – | – | – |
| graphhopper-flex | – | – | – |
| graphhopper-ch | – | – | – |
| api-astar | 2152 | 10767 | 30185 |
| gds-roundtrip | – | – | – |
| snap | – | – | – |

![wykres foot](bench/results/foot/chart.svg)

#### Profil: bike

Czas wyszukiwania jednego zapytania w ms, mediana / 95. percentyl po parach.

| Silnik | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 3.42 / 7.59 | 13.30 / 25.11 | 28.52 / 36.75 |
| astar | 1.33 / 3.15 | 5.68 / 14.15 | 15.90 / 34.28 |
| bidirectional-astar | 2.62 / 7.53 | 15.05 / 32.69 | 38.28 / 72.69 |
| gds-dijkstra | 9.11 / 14.56 | 21.00 / 35.25 | 39.70 / 53.24 |
| graphhopper-flex | 7.47 / 20.47 | 35.86 / 85.75 | 90.09 / 190.15 |
| graphhopper-ch | 1.64 / 2.30 | 2.33 / 3.23 | 2.89 / 3.95 |
| api-astar | 1.63 / 3.71 | 5.94 / 13.84 | 15.54 / 32.87 |
| gds-roundtrip | 3.24 / 3.76 | 3.13 / 3.56 | 3.18 / 3.54 |
| snap | 0.13 / 0.14 | 0.13 / 0.15 | 0.13 / 0.14 |

Odwiedzone węzły na zapytanie (mediana po parach); kreska oznacza, że silnik tego nie podaje.

| Silnik | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 8752 | 33651 | 67852 |
| astar | 2218 | 10433 | 27357 |
| bidirectional-astar | 3969 | 22839 | 59277 |
| gds-dijkstra | – | – | – |
| graphhopper-flex | – | – | – |
| graphhopper-ch | – | – | – |
| api-astar | 2218 | 10433 | 27357 |
| gds-roundtrip | – | – | – |
| snap | – | – | – |

![wykres bike](bench/results/bike/chart.svg)

#### Trasa w porównaniu z naszą: foot, graphhopper-flex

Stosunki to wartość drugiego silnika podzielona przez naszą, po parach, dla których znalazł trasę; silniki mają różne modele kosztu, więc stosunku 1 się nie spodziewamy.

| Przedział | Pary | Brak trasy | Stosunek dystansu: mediana (p5 - p95) | Stosunek czasu: mediana |
|---|---|---|---|---|
| short 1-3 km | 100 | 0 | 1.00 (0.97 - 1.02) | 1.00 |
| medium 3-8 km | 100 | 0 | 1.00 (0.99 - 1.02) | 1.00 |
| long 8-15 km | 100 | 0 | 1.01 (0.99 - 1.02) | 1.00 |

#### Trasa w porównaniu z naszą: bike, graphhopper-flex

Stosunki to wartość drugiego silnika podzielona przez naszą, po parach, dla których znalazł trasę; silniki mają różne modele kosztu, więc stosunku 1 się nie spodziewamy.

| Przedział | Pary | Brak trasy | Stosunek dystansu: mediana (p5 - p95) | Stosunek czasu: mediana |
|---|---|---|---|---|
| short 1-3 km | 100 | 0 | 1.00 (0.84 - 1.17) | 0.91 |
| medium 3-8 km | 100 | 0 | 1.01 (0.93 - 1.13) | 0.90 |
| long 8-15 km | 100 | 0 | 1.01 (0.95 - 1.13) | 0.89 |

Zmierzono na: AMD Ryzen 7 8845HS w/ Radeon 780M Graphics, 16 cores, 31 GB RAM, Windows 11 10.0 (amd64), OpenJDK 64-Bit Server VM 25.0.4, max heap 4096 MB, 2026-11-08. seed 42, 100 par na przedział, 3 przebiegów rozgrzewki, 5 przebiegów pomiarowych.

Metoda i zastrzeżenia: [ADR-0006](docs/pl/adr/0006-benchmark.md).
<!-- bench:end -->

Dane map: © współtwórcy OpenStreetMap, ODbL.
