# F2 Algorytmy: specyfikacja

## Cel
Własne implementacje Dijkstry, A* i A* dwukierunkowego na grafie CSR w pamięci, z modelami kosztu czasu dla `foot` i `bike`.

## Projekt
- `graph/RoutingGraph`: tablice CSR (sąsiedztwo w przód i wstecz), budowane z `ImportedGraph` dla danego profilu.
  Odcinek daje łuk w przód oraz, gdy profil pozwala jechać w drugą stronę, łuk wsteczny
  (`bike_oneway` blokuje go dla rowerów; piesi zawsze dostają oba).
- `cost/Profile`: prędkość zależna od `highway` i nawierzchni; koszt łuku = długość / prędkość (sekundy). Maksymalna prędkość
  profilu (pieszo 5 km/h, rower 18 km/h) jest podstawą heurystyki.
- `cost/Heuristic`: odległość haversine w linii prostej / maksymalna prędkość (dopuszczalna i spójna) albo zero.
- `algo/`: `Dijkstra`, `AStar`, `BidirectionalAStar` za interfejsem `ShortestPathAlgorithm`; wynik `PathResult` (koszt, węzły, łuki,
  liczba zdjętych węzłów, nanosekundy).

## Kryteria akceptacji
1. Testy na małych grafach ze znaną odpowiedzią przechodzą dla wszystkich trzech algorytmów (linia, romb, jednokierunkowy,
   brak trasy, start = cel oraz graf, w którym pierwszy punkt spotkania dwóch przeszukiwań NIE jest optymalny).
2. Test właściwości: dla co najmniej 1000 losowych par na losowym grafie (stały seed) koszt A* i A* dwukierunkowego równa się
   kosztowi Dijkstry, „brak trasy” się zgadza, a każda trasa jest poprawnym łańcuchem łuków o sumie kosztów równej kosztowi.
3. Testy kosztu: żadna prędkość nie przekracza maksimum profilu (więc heurystyka jest dopuszczalna); schody nie są dla rowerów;
   nawierzchnie nieutwardzone są wolniejsze.
4. Testy grafu: jednokierunkowe odcinki rowerowe dają jeden łuk, pieszo dwa; odcinki niedozwolone dla profilu nie dają łuków.
5. Wyrocznia GDS (Testcontainers z wtyczką GDS): koszt naszej Dijkstry równa się `gds.shortestPath.dijkstra` dla każdej pary
   start/cel na mini grafie, dla obu profili.
6. Test demonstracyjny pokazuje, że heurystyka przeszacowująca może dać trasę nieoptymalną.
7. Istnieją `docs/*/explain/algo.md` i `cost.md` z pytaniami kontrolnymi. Bramka: autor potwierdza w dzienniku agenta.
