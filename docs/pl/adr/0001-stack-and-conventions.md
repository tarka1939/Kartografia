# ADR-0001: Stack i konwencje

Status: zaakceptowany (2026-11-08)

## Kontekst
Mikroprojekt uczelniany i pozycja w portfolio: routing rowerowy i pieszy na grafie OSM w Neo4j z własnymi
algorytmami Dijkstra / A* / A* dwukierunkowy. Autor ma już stronę portfolio na Angularze + Spring Boot.

## Decyzje
- **Backend:** Spring Boot 3.5.16, docelowo Java 21 (budowane na JDK 25), **Maven** (Gradle nie jest zainstalowany, Maven tak).
- **Frontend:** Angular 21 (CLI 21 to najnowsza wersja główna obsługująca lokalny Node 24.14).
  Własny mały serwis i18n oparty na sygnałach zamiast biblioteki (mniej zależności, łatwo go wyjaśnić).
- **Baza:** Neo4j 5.26 Community z Graph Data Science 2.13 (sprawdzone: `gds.version()` = 2.13.14) jako wyrocznia.
- **Biblioteka mapy:** Leaflet (zmiana wymaga ADR w F4). Prostsza niż MapLibre GL, wystarcza do tras GeoJSON na kafelkach rastrowych.
- **Koszt domyślny:** czas przejazdu. Heurystyka A* = odległość haversine / maksymalna prędkość profilu; mnożniki kosztu muszą być >= 1.
- **Zasady językowe:** dokumentacja po polsku i angielsku (`docs/pl`, `docs/en`, ten sam zestaw plików, pilnowany przez
  `scripts/check-docs-parity.sh` w CI); interfejs www PL/EN; kod, komentarze, identyfikatory i commity po angielsku.
- **Strefa autorska:** OFF; agent implementuje moduły rdzenia i pisze `docs/*/explain/` z pytaniami kontrolnymi.

## Konsekwencje
CI zawodzi, gdy drzewa dokumentacji PL i EN się rozjadą. Każdy dokument powstaje dwa razy i musi być zsynchronizowany.
