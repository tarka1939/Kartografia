# ADR-0003: Algorytmy i model kosztu

Status: zaakceptowany (2026-11-08)

## Decyzje
- **Graf w pamięci (CSR)** z sąsiedztwem w przód i wstecz, jeden graf na profil. Łuki: w przód zawsze (jeśli dozwolone),
  wstecz, o ile profil tego nie zabrania (`bike_oneway`). Uzasadnienie: ADR-0002 zapisuje jeden odcinek na ulicę; graf do routingu go rozwija.
- **Kolejka priorytetowa: `java.util.PriorityQueue` z leniwym usuwaniem** (przy każdej poprawie wkładamy nowy wpis, a
  nieaktualne pomijamy po zdjęciu) zamiast kopca z `decrease-key`. Prościej, łatwo to wyjaśnić, O(log n) na wstawienie; dodatkowe
  wpisy są ograniczone liczbą łuków. Własny kopiec indeksowany to możliwa późniejsza optymalizacja.
- **Koszt = czas przejazdu w sekundach**: `długość / (prędkość bazowa(highway) * współczynnik nawierzchni)`. Zapis kosztu jako
  prędkości ze współczynnikami <= 1 to to samo co mnożnik >= 1 względem prędkości maksymalnej i czyni dopuszczalność strukturalną.
- **Prędkości (km/h):** pieszo 5 (schody 3); rower wg klasy drogi (cycleway 18 ... primary 12, path 10, footway/pedestrian/bridleway 8),
  razy współczynnik nawierzchni (utwardzona 1,0, kocie łby 0,6, żwir 0,65, piasek/błoto 0,4). To założenia, nie pomiary;
  są zwykłymi stałymi w `Profile`.
- **Heurystyka** `h(a, b) = haversine(a, b) / maxSpeed(profil)`. Dopuszczalna, bo każdy łuk kosztuje co najmniej
  `długość / maxSpeed`, a łuk nigdy nie jest krótszy niż linia prosta między jego końcami. Spójna, bo haversine spełnia
  nierówność trójkąta. Dlatego A* zdejmuje każdy węzeł najwyżej raz.
- **A* dwukierunkowy**: w stylu Pohla, każdy kierunek ma własną heurystykę (do celu, od startu). Stop, gdy
  `minimalny klucz którejkolwiek kolejki >= mu` (najlepsza znaleziona trasa). Celowo NIE używamy warunku „fronty się spotkały”.
  Wariant ze zrównoważonymi potencjałami (Ikeda) to udokumentowana alternatywa, niewybrana dla prostoty.
- **GDS jako wyrocznia: tylko `dijkstra`**. `gds.shortestPath.astar` używa heurystyki odległości geograficznej w metrach,
  a nasze wagi są w sekundach, więc ta heurystyka byłaby dla wyroczni niedopuszczalna.
- **Pakiety:** `dev.kartografia.routing.{graph,cost,algo}` (odpowiedniki `routing/algo`, `routing/cost` z handoffu).

## Konsekwencje
Alokacja na zapytanie to O(n) (tablice odległości). Dla MVP to w porządku; benchmark (F5) pokaże, ile to kosztuje.
Każdy przyszły składnik kosztu, który może spaść poniżej `długość / maxSpeed` (np. bonus za zjazd), psuje dopuszczalność
i wymaga spójnego obniżenia `maxSpeed`.
