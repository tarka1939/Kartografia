# ADR-0004: Udostępnianie tras (ładowanie, przyciąganie, składowe, kontrakt API)

Status: przyjęty (F3). Opiera się na ADR-0002 (graf w Neo4j) i ADR-0003 (graf CSR, algorytmy, koszt).

## Decyzje

### 1. Graf ładowany z Neo4j do pamięci przy starcie
Dwa skany Cypher (węzły, odcinki) odtwarzają `ImportedGraph`, a `RoutingGraph.from(imported, profile)` buduje po jednym grafie CSR na
profil. Loader i testy importera dzielą więc ten sam kod budowy łuków i kosztu. Neo4j pozostaje źródłem prawdy (import, wyrocznia GDS,
benchmark); zapytania HTTP nigdy nie dotykają bazy.
Odrzucone: zapytanie do Neo4j przy każdym żądaniu. Jest o rzędy wielkości wolniejsze i mierzyłoby sterownik bazy, a nie nasze algorytmy.
Konsekwencja: API wymaga działającego Neo4j z zaimportowanym grafem przy starcie. Jeśli ładowanie się nie uda, serwer i tak wstaje i
odpowiada `503 GRAPH_NOT_READY`; trzeba naprawić przyczynę i zrestartować. Odcinki czytamy `ORDER BY seg_id`, więc kolejność łuków, a z
nią rozstrzyganie remisów między trasami o równym koszcie, jest taka sama po każdym restarcie.

### 2. Przyciąganie klikniętych punktów w pamięci, pełnym przeglądem
Dla każdego żądania najbliższy węzeł znajdujemy przeglądając dozwolony zbiór węzłów (p. 3) z odległością równoprostokątną (tanią), a
odległość zwycięzcy liczymy potem haversine. Przy ok. 160 tys. węzłów to rząd milisekundy; koszt zmierzymy w F5, a indeks siatkowy
jest planowanym ulepszeniem tylko wtedy, gdy pomiar tego zażąda.
Odrzucone na razie: indeks POINT w Neo4j. Działa (przetestowany w F1), ale kosztuje zapytanie do bazy przy każdym kliknięciu i bez dodatkowych
danych nie filtruje po składowej. Indeks zostaje w schemacie na potrzeby benchmarku i zapytań ad hoc.
Kliknięcie dalej niż `routing.max-snap-distance-m` (domyślnie 500 m) od najbliższego dozwolonego węzła jest odrzucane, a nie po cichu
przenoszone przez pół miasta.

### 3. Przyciąganie tylko do największej silnie spójnej składowej
Tereny prywatne, ślepe ulice jednokierunkowe i kawałki odcięte przez bbox tworzą małe wyspy. Kliknięcie na wyspie dałoby mylące „brak
trasy”. Dla każdego profilu liczymy silnie spójne składowe (iteracyjny Tarjan; silnie, bo jednokierunkowość rowerowa czyni osiągalność
asymetryczną) i przyciągamy tylko do największej. Dowolne dwa przyciągnięte punkty są wtedy wzajemnie osiągalne, więc `NO_ROUTE` nie
zdarza się w normalnej pracy; i tak jest zaimplementowany (`404`) jako odpowiedź obronna.
Kompromis: kliknięcie na wyspie trafia do głównej sieci, a odpowiedź podaje odległość przyciągnięcia. Użytkownik nie dostaje
komunikatu „kliknąłeś wyspę”. Rozmiar odrzuconej części pokazuje `/api/meta`, więc jest widoczny, a nie ukryty.

### 4. Kontrakt API
- `GET /api/route?from=lat,lon&to=lat,lon&profile=foot|bike&algo=dijkstra|astar|bidirectional-astar` (domyślnie `bike`, `astar`).
- Sukces: GeoJSON `Feature` z `LineString` (współrzędne `[lon, lat]`, jak wymaga GeoJSON) i statystykami w `properties`: `distanceM`,
  `durationS` (koszt ścieżki), `settledNodes`, `computeMs` (tylko wyszukiwanie), `start`/`end` (punkt po przyciągnięciu i odległość
  przyciągnięcia). Linia zaczyna i kończy się w przyciągniętych węzłach, nie w klikniętych punktach.
- Błąd: JSON `{status, code, message}`. `code` jest stabilny i to on jest tłumaczony przez dwujęzyczny frontend; `message` jest po
  angielsku, dla logów i użytkowników API. Kody: `MISSING_PARAMETER`, `INVALID_COORDINATES`, `INVALID_PROFILE`, `INVALID_ALGORITHM` (400),
  `START_OUT_OF_COVERAGE`, `END_OUT_OF_COVERAGE` (422), `NO_ROUTE` (404), `GRAPH_NOT_READY` (503).
- `GET /api/meta`: profile, algorytmy, granice grafu, liczby węzłów i łuków na profil oraz rozmiary składowych.
- OpenAPI 3 ze springdoc 2.8.17: `/v3/api-docs`, interfejs pod `/swagger-ui.html`.
- Brak CORS i uwierzytelniania: serwer deweloperski Angulara używa proxy (F4), a to lokalny projekt studencki.

## Czego jeszcze nie zweryfikowano
Czas ładowania i pamięć na prawdziwym grafie Gdańska, opóźnienie przyciągania i udział węzłów poza największą składową są mierzone
w przebiegu F3 na prawdziwych danych i zapisane w dzienniku agenta. Niczego nie porównano z GraphHopperem (F5).
