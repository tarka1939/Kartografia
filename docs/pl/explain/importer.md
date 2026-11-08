# Importer: jak działa i jak go obronić

Kod: `backend/src/main/java/dev/kartografia/routing/importer/`. Reguły i decyzje: ADR-0002.

## Potok
Plik OSM → `OsmReader` → `OsmData` → `GraphBuilder` → `ImportedGraph` → `Neo4jGraphWriter` → Neo4j.

| Krok | Co się dzieje | Gdzie |
|---|---|---|
| 1. Odczyt | PBF czytany w dwóch przebiegach: najpierw drogi (tylko routowalne, zbieramy id węzłów), potem tylko potrzebne węzły w bbox. XML (testy) w jednym przebiegu. | `OsmPbfReader.read` (:29), `OsmXmlReader.read` (:20) |
| 2. Klasyfikacja | Tagi → pieszo / rower / jednokierunkowość roweru / odwrócenie. | `WayClassifier.classify` (:34), `bikeDirection` (:56), `bikesMayGoAgainstTraffic` (:66) |
| 3. Przycięcie | Droga jest cięta na ciągi węzłów znanych (w bbox); ciągi krótsze niż 2 węzły odpadają. | `GraphBuilder.clip` (:60) |
| 4. Zliczanie | `uses[id]` = liczba miejsc, w których węzeł `id` występuje we wszystkich fragmentach. | `GraphBuilder.build` (:36) |
| 5. Cięcie | Węzeł jest punktem cięcia, jeśli występuje 2+ razy albo kończy fragment (`isCut`, :47). Każda część między punktami to odcinek; węzły pośrednie trafiają do geometrii. | `GraphBuilder.build` (:47), `segment` (:82) |
| 6. Normalizacja | `oneway=-1` odwraca końce i geometrię (:96), więc `from → to` to zawsze dozwolony kierunek roweru. | `GraphBuilder.segment` |
| 7. Zapis | Ograniczenie i indeksy, usunięcie starego grafu, ładowanie paczkami po 5000, odczyt liczb z bazy. | `Neo4jGraphWriter.replaceGraph` (:24), `createSchema` (:83) |

## Niezmienniki
- Każdy koniec odcinka jest węzłem grafu (test: `everySegmentEndpointIsAJunction`).
- Żaden pośredni węzeł OSM nie jest skrzyżowaniem, chyba że dotyka go inna droga (`junctionsAreSharedNodesAndWayEndsOnly`).
- Identyfikatory odcinków `wayId:index` są unikalne (`segmentIdsAreUnique`).
- Długość odcinka to suma odległości haversine kolejnych punktów jego geometrii.
- Reimport = wyczyść i załaduj, więc powtórzenie daje identyczne liczby (test Testcontainers i prawdziwy wycinek: 161 842 węzłów, 219 362 odcinków za każdym razem).

## Dlaczego taki model
- **Węzły tylko tam, gdzie drogi się spotykają**: mniej węzłów (ok. 162 tys. zamiast 413 tys. węzłów dróg w boxie Gdańska), więc Dijkstra i A* dotykają mniej elementów. Geometria zostaje na krawędzi, żeby dało się narysować trasę.
- **Kierunek krawędzi = kierunek roweru**: jednokierunkowość to jedna flaga zamiast dwóch skierowanych krawędzi na ulicę. Kod routingu (F2) rozwinie to w łuki skierowane: do przodu zawsze, wstecz tylko gdy `!bike_oneway`.
- **Piesi ignorują jednokierunkowość**: uproszczenie; prawdziwe ograniczenia dla pieszych są rzadkie.

## Odrzucone alternatywy
- Skierowane krawędzie w obu kierunkach w bazie: podwaja dane i utrudnia rozumowanie o zmianach tagów.
- Import każdego węzła OSM jako węzła grafu: proste, ale ok. 2,5 raza więcej węzłów (413 tys. wobec 162 tys.) i więcej pamięci.
- Reimport przez `MERGE`: zostawia stare dane z poprzednich wycinków; wyczyść i załaduj jest prostsze i poprawne.
- Jeden przebieg po PBF: niebezpieczny, bo parallelpbf nie gwarantuje, że węzły przyjdą przed drogami.

## Znane ograniczenia
Zakazy skrętu (`type=restriction`) są ignorowane. Drogi są przycinane do bbox, więc trasy nie wyjdą poza box. Nawierzchnia jest zapisywana, ale używana dopiero w F2. Interpretowany jest tylko jeden zestaw tagów (zob. ADR-0002).

## Pytania kontrolne
<details><summary>1. Dlaczego węzeł występujący raz w środku drogi nie jest skrzyżowaniem?</summary>

Bo nic innego nie może tam wjechać ani zjechać, więc nie ma tam decyzji routingu. Trzymanie go jako węzła grafu tylko dodawałoby pracy. Jego współrzędne trafiają do geometrii odcinka (rysowanie i długość).
</details>

<details><summary>2. Dlaczego zamknięte rondo daje dwa odcinki, a nie jeden?</summary>

Pierścień zaczyna się i kończy w tym samym węźle (występuje dwa razy, więc jest skrzyżowaniem), a węzeł, w którym dochodzi inna droga, też jest skrzyżowaniem. Cięcie w obu miejscach daje dwa odcinki. Jeden odcinek z węzła do niego samego ukryłby drugie wejście.
</details>

<details><summary>3. Jak obsługiwane jest `oneway=-1` i dlaczego w tym miejscu?</summary>

Krawędź jest odwracana przy budowie (zamiana końców, odwrócenie geometrii), więc dalej `from → to` zawsze znaczy dozwolony kierunek. Inaczej każdy konsument (algorytmy, API, benchmark) musiałby pamiętać o szczególnym przypadku.
</details>

<details><summary>4. Ulica ma `oneway=yes` i `cycleway=opposite_lane`. Co dostają rowery i piesi?</summary>

Rowery: oba kierunki (`bike_oneway=false`) dzięki pasowi kontraruchu. Piesi: oba kierunki, jak zawsze.
</details>

<details><summary>5. Dlaczego PBF czytamy w dwóch przebiegach?</summary>

parallelpbf dekoduje bloki na wielu wątkach i nie gwarantuje kolejności callbacków. W jednym przebiegu można zobaczyć drogę przed współrzędnymi jej węzłów. Przebieg 1 zbiera drogi i id ich węzłów, przebieg 2 tylko współrzędne tych węzłów, co nie zależy od kolejności.
</details>

<details><summary>6. Co psuje się na granicy bbox i jak to obsługujesz?</summary>

Droga może wyjść poza box. Węzły na zewnątrz nie mają współrzędnych, więc tniemy drogę na ciągi znanych węzłów i odrzucamy ciągi krótsze niż 2. Wynik może zawierać drobne ślepe fragmenty przy brzegu, a trasy nie mogą korzystać z dróg poza boxem.
</details>

<details><summary>7. Dlaczego w writerze `CREATE`, a nie `MERGE`?</summary>

Graf jest wcześniej czyszczony, więc dane są nowe; `CREATE` jest szybsze i nigdy po cichu nie scala dwóch różnych rzeczy. Ograniczenie unikalności na `osm_id` sprawi, że duplikat zakończy się głośnym błędem.
</details>

<details><summary>8. Wymień dwie rzeczy, którymi routing rowerowy z tego grafu różni się od GraphHoppera.</summary>

Brak zakazów skrętu oraz dużo prostszy model dostępu i nawierzchni (np. schody nigdy nie są dla rowerów, a jednokierunkowość dla pieszych jest ignorowana). Różnice trzeba opisać, a nie „dostrajać”.
</details>
