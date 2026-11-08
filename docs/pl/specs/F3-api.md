# F3 API: specyfikacja

Cel: API HTTP zwracające najkrótszą trasę rowerową lub pieszą między dwoma punktami jako GeoJSON ze statystykami, z użyciem naszych
algorytmów na grafie w pamięci. Decyzje: ADR-0004.

## Zakres
- Loader: Neo4j do `ImportedGraph` do jednego `RoutingGraph` na profil, trzymanych w `GraphStore`.
- Silnie spójne składowe dla każdego profilu; przyciąganie do największej.
- `GET /api/route`, `GET /api/meta`, model błędów ze stabilnymi kodami, OpenAPI.
- Poza zakresem: frontend (F4), benchmark (F5), zakazy skrętu, uwierzytelnianie, CORS.

## Kryteria akceptacji
1. Loader odtwarza zaimportowany graf: te same identyfikatory węzłów, te same odcinki (pola i geometria), te same łuki na profil co
   wynik importera w pamięci (Testcontainers, `mini.osm`).
2. Silnie spójne składowe: dwa węzły są w jednej składowej wtedy i tylko wtedy, gdy każdy osiąga drugi (test właściwości względem
   przeglądu osiągalności); największa jest znajdowana poprawnie.
3. Przyciąganie zwraca najbliższy dozwolony węzeł i jego odległość; nigdy nie zwraca węzła spoza największej składowej.
4. `GET /api/route` zwraca `Feature`/`LineString` w kolejności `[lon, lat]`, której długość równa się sumie odcinków ścieżki, łuki
   odwrócone są rysowane w dobrą stronę, a punkty styku nie są powielane.
5. Wszystkie trzy algorytmy zwracają to samo `distanceM`/`durationS` dla tego samego żądania.
6. Błędne dane są odrzucane kodami z ADR-0004 i właściwym statusem HTTP; nic nie zwraca śladu stosu.
7. Punkt dalej niż limit przyciągania daje `START_OUT_OF_COVERAGE` lub `END_OUT_OF_COVERAGE`.
8. Przed załadowaniem grafu `/api/route` i `/api/meta` zwracają `503 GRAPH_NOT_READY`.
9. `/v3/api-docs` wymienia `/api/route` i `/api/meta`.
10. Od początku do końca na prawdziwym grafie Gdańska: trasa dla prawdziwego startu i celu, trzy algorytmy się zgadzają, czas
    ładowania, pamięć i opóźnienie żądania zapisane w dzienniku agenta.

## Definicja ukończenia
`mvn -f backend verify` jest zielone; punkty 1–9 pokrywają nazwane testy; punkt 10 to zapisany ręczny przebieg z `curl`.
