# ADR-0006: Projekt benchmarku

Status: przyjęty (F5). Opiera się na ADR-0003 (algorytmy, koszt) i ADR-0004 (graf w pamięci).

## Decyzje
1. **Własny harness w module backendu, a nie JMH.** Uruchamiany z `--bench.run=true` (bez serwera WWW), ładuje z Neo4j ten sam graf,
   który serwuje API, i mierzy całe zapytania trwające od 1 do 100 ms. JMH jest zrobiony do mikro-benchmarków i dodałby drugą
   konfigurację budowania, forki i przetwarzanie adnotacji; projekt potrzebuje rozkładu czasów par na stałym zbiorze par, co daje mały
   harness. Cena: rozgrzewkę i szum trzeba obsłużyć samemu, więc protokół jest opisany poniżej, a harness ma testy.
2. **Pary.** Z ziarnem (`Random(seed)`, domyślnie 42), losowane z największej silnie spójnej składowej każdego profilu (każda para ma trasę)
   i rozwarstwione według odległości w linii prostej na trzy przedziały (krótki 1 do 3 km, średni 3 do 8 km, długi 8 do 15 km), po tyle samo
   w przedziale (domyślnie 100). Wszystkie silniki dostają dokładnie te same pary. Przedział, którego nie da się wypełnić, to błąd, a nie
   cichy niedobór.
3. **Protokół.** `W` przebiegów rozgrzewki po wszystkich parach (domyślnie 3, nie są zapisywane), potem `R` przebiegów pomiarowych
   (domyślnie 5). W przebiegu kolejność to silnik po silniku po wszystkich parach, a kolejność silników jest obracana między
   przebiegami, żeby żaden silnik nie biegł zawsze pierwszy ani zawsze po tym samym sąsiedzie. Czas pary to mediana jej `R` pomiarów;
   komórka raportu to mediana, 95. percentyl (najbliższa ranga) i średnia po parach przedziału. Sprzęt, system, JVM i sterta są zapisywane
   razem z wynikami.
4. **Co jest mierzone.** Własne algorytmy: samo wyszukiwanie (`PathResult.nanos`, bez przyciągania i geometrii). GDS: czas zegarowy jednego
   wywołania Cypher przez Bolt, czyli z podróżą po sieci, dwoma wyszukaniami węzłów i odesłaniem ścieżki. Ten narzut jest mierzony osobno
   (to samo wywołanie dla węzła źródłowego bez wyszukiwania) i wypisany obok wierszy GDS; nigdy nie jest odejmowany. Dwa dodatkowe wiersze
   domykają luki z F3: samo przyciąganie oraz `RouteService` od początku do końca w procesie (przyciąganie, A*, geometria).
5. **Zgodność jest warunkiem wstępnym.** W każdym przebiegu, dla każdej pary, wszystkie silniki muszą zwrócić ten sam koszt (tolerancja
   względna 1e-6), inaczej przebieg przerywa się z podaniem pary i silników. Wyniku szybkości błędnego algorytmu się nie podaje.
6. **Porównanie z GDS: tylko Dijkstra, na naszych krawędziach.** Krawędzie i koszty naszego grafu są rzutowane do GDS (agregacja Cypher,
   bez zapisów do bazy), więc obie strony przeszukują identyczny graf ważony. GDS A* pominięto: o ile wiem, przyjmuje heurystykę
   haversine na właściwościach szerokości i długości i nie da się jej przeskalować na sekundy, więc przy koszcie czasowym nie byłaby
   dopuszczalna. Nie sprawdzone w dokumentacji GDS; jeśli okaże się to błędne, harness trzeba rozszerzyć.
7. **GraphHopper 11.1 (etap B; autor zgodził się na zależność i zbudowanie jego grafu z lokalnego PBF).** W procesie, wbudowane modele `foot`
   i `bike`, dwa silniki na jednej instancji: `graphhopper-flex` (hierarchie kontrakcji wyłączone, wyszukiwanie na grafie bez
   przetwarzania wstępnego, najbliższe naszemu) i `graphhopper-ch` (hierarchie kontrakcji, wymagają przetwarzania wstępnego; czas importu
   jest raportowany). GraphHopper ma własny model kosztu, własne przyciąganie i własny graf, więc równości się nie spodziewamy: nie wchodzi
   w sprawdzanie zgodności, a osobna tabela podaje dla każdego przedziału medianę i zakres 5. do 95. percentyla dystansu i czasu
   GraphHoppera podzielonych przez nasze oraz liczbę par, dla których nie znalazł trasy. Różnice opisujemy, nie „poprawiamy”. Dwa znane
   źródła: graf GraphHoppera powstaje z całego wycinka Pomorskiego, bez przycięcia do naszego prostokąta (przycięcie wymaga narzędzia,
   którego nie mam), więc trasa może wyjść poza prostokąt; oraz jego prędkości i priorytety różnią się od naszych. Jego zmierzony czas to
   czas zegarowy `hopper.route` (przyciąganie, wyszukiwanie i budowa odpowiedzi), więc porównywalny wiersz po naszej stronie to `api-astar`,
   a nie wiersze z samym wyszukiwaniem. Z tego powodu sterta JVM benchmarku jest podniesiona do 4 GB.
8. **Wyjście** w `bench/results/<profil>/`: `results.json` (wszystkie liczby), `results.md` (tabela), `chart.svg` (mediana czasu na silnik
   i przedział, oś logarytmiczna). Tabele w README są nadpisywane między znacznikami `<!-- bench:start -->` i `<!-- bench:end -->`
   w obu językach tym samym poleceniem (`bash bench/run.sh`).

## Niesprawdzone / ograniczenia
- Dwa pełne przebiegi na tej samej maszynie różniły się w czasie bezwzględnym nawet o 54% (liczby odwiedzonych węzłów były identyczne),
  przyczyna nieznana. Wiarygodna jest kolejność silników i liczby węzłów, nie dokładne milisekundy.
- Jedna maszyna, jedna konfiguracja uruchomienia; brak twierdzeń o innym sprzęcie.
- Nieskontrolowane źródła szumu: inne procesy, skalowanie częstotliwości CPU, pauzy GC (sterta ustawiona jawnie, GC domyślny).
- GDS Community i jeden kontener `neo4j`: współbieżność nie jest testowana, wszystkie zapytania są sekwencyjne.
