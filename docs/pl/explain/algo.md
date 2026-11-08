# Algorytmy: Dijkstra, A*, A* dwukierunkowy

Kod: `backend/src/main/java/dev/kartografia/routing/algo/` i `graph/RoutingGraph.java`. Decyzje: ADR-0003.
Model kosztu i heurystyka: zob. `cost.md`.

## Graf, na którym działają algorytmy
`RoutingGraph` to graf CSR dla jednego profilu. Łuki są posortowane po początku, więc łuki wychodzące z węzła `u` mają numery
`outBegin(u) .. outEnd(u)-1`, a przeglądanie to ciasna pętla po tablicach. Drugi indeks zawiera łuki wchodzące do każdego węzła
(potrzebny wyszukiwaniu wstecznemu). Zaimportowany odcinek daje jeden łuk w przód oraz, jeśli profil może jechać w drugą stronę,
jeden łuk wsteczny (`RoutingGraph.from`, :85; `Profile.allowsBackward`, `Profile.java`:41). Oba indeksy budowane są
sortowaniem przez zliczanie (`RoutingGraph.java`:53 i :74).

## Dijkstra
```
dist[source] = 0; push(source, 0)
dopóki kolejka niepusta:
    u = pop();  jeśli settled[u]: pomiń;  settled[u] = true
    jeśli u == target: stop
    dla każdego łuku u -> v:  jeśli dist[u] + koszt < dist[v]:  dist[v] = ..., parent[v] = łuk, push(v, dist[v])
```
**Niezmiennik:** gdy `u` zostaje zdjęty po raz pierwszy, `dist[u]` jest prawdziwą najkrótszą odległością.
*Szkic dowodu.* Załóżmy, że istnieje tańsza ścieżka do `u`. Weźmy jej pierwszy węzeł `y`, który nie jest zdjęty; jego poprzednik
`x` jest zdjęty, więc (z indukcji) `dist[x]` jest dokładne i łuk `x -> y` został zrelaksowany, czyli `dist[y] <=` koszt prefiksu
ścieżki `<=` koszt całej tańszej ścieżki `< dist[u]` (koszty nieujemne). Wtedy `y` ma w kolejce klucz mniejszy niż `u` i zostałby
zdjęty wcześniej. Sprzeczność. Dlatego `RoutingGraph.Builder.addArc` odrzuca koszty ujemne.

Leniwe usuwanie: poprawa `dist[v]` wkłada nowy wpis; stary zostaje w kolejce i jest pomijany po zdjęciu, bo `settled[v]` jest już
prawdą (`Dijkstra.java`:40).

Złożoność: co najwyżej jedno wstawienie na łuk plus jedno, każde `O(log m)`, czyli `O((n + m) log m)` czasu; `O(n + m)` pamięci na
kolejkę i `O(n)` na tablice, alokowane przy każdym zapytaniu.

## A*
Ta sama pętla, ale kluczem jest `g(v) + h(v, target)`. Przy heurystyce **spójnej** (`h(u) <= koszt(u,v) + h(v)` oraz
`h(target) = 0`) zdefiniujmy koszty zredukowane `c'(u,v) = koszt(u,v) + h(v) - h(u) >= 0`. Każda ścieżka od startu do celu zmienia
koszt pod `c'` o tę samą stałą `h(target) - h(source)`, więc ścieżka optymalna jest ta sama, a A* *jest* Dijkstrą na `c'`.
Niezmiennik Dijkstry obowiązuje, więc zdjętych węzłów nigdy nie otwieramy ponownie (`AStar.java`:49 pominięcie, :58 relaksacja).
Dopuszczalność (nigdy powyżej prawdziwego kosztu) wynika ze spójności i `h(target) = 0`.

**Jeśli `h` przeszacowuje**, dobry węzeł może dostać zbyt duży klucz i cel zostanie zdjęty gorszą drogą.
`OverestimatingHeuristicTest` ma przykład z 4 węzłami: najlepszy koszt 6, A* z kłamliwym `h(2) = 100` zwraca 11.

## A* dwukierunkowy
Dwa przeszukiwania A*: w przód od startu po łukach wychodzących (klucz `gF(v) + h(v, target)`) i wstecz od celu po łukach
wchodzących (klucz `gR(v) + h(source, v)`). Wspólna wielkość to `mu`, koszt najlepszej dotąd zobaczonej pełnej ścieżki: gdy jedno
przeszukiwanie przegląda łuk, którego drugi koniec ma już etykietę od przeciwnego, suma jest kosztem prawdziwej ścieżki
(`BidirectionalAStar.java`:80 i :98). Łuk spotkania jest zapamiętywany, by złożyć ścieżkę z obu drzew (`PathBuilder.joinTrees`, :31).

**Warunek stopu** (`BidirectionalAStar.java`:69): zatrzymaj, gdy najmniejszy klucz w którejkolwiek kolejce jest `>= mu`.
*Szkic dowodu.* Załóżmy, że istnieje ścieżka `P*` o koszcie `C* < mu`. Patrzymy tylko na przeszukiwanie w przód, które jest
dokładnym A*. Niech `v` będzie pierwszym węzłem `P*` jeszcze nie zdjętym w przód (istnieje, inaczej łuk do celu ustawiłby już
`mu <= C*`). Jego poprzednik jest zdjęty z dokładnym `g`, więc `v` jest w kolejce z `g(v) = dist(v)` i kluczem `dist(v) + h(v) <=
dist(v) + dist(v -> target) = C* < mu` (dopuszczalność). Zatem najmniejszy klucz w przód jest poniżej `mu` i reguła by nie
zatrzymała. Sprzeczność. (Ten sam argument działa dla przeszukiwania wstecz, więc wystarczy każdy z warunków osobno.)

**Zła reguła** to „zatrzymaj, gdy przeszukiwania się zetkną”. Pierwszy węzeł zetknięcia może leżeć na gorszej ścieżce:
`SmallGraphsTest.firstMeetingPointIsNotOptimal` ma `0-1-3 = 101` i `0-2-4-3 = 4`. Sprawdziłem, że test ma zęby: po tymczasowej
podmianie warunku na „stop, gdy `mu` jest skończone” ten test i test właściwości padają.

Krok wykonuje strona z mniejszym kluczem (`topF <= topR`).

## Jak testujemy poprawność
- Ręczne grafy (linia, romb, kierunek, łuki równoległe, koszt zero, nieosiągalny, start = cel, pułapka powyżej) dla wszystkich
  trzech algorytmów: `SmallGraphsTest`.
- Test właściwości: 1500 losowych par ze stałym seedem na losowym „mieście” 30 x 30 z ulicami jednokierunkowymi. A* i A*
  dwukierunkowy (z haversine i z heurystyką zerową) dają ten sam koszt co Dijkstra, zgadzają się co do „brak trasy”, a każda
  ścieżka jest poprawnym łańcuchem łuków o sumie kosztów równej kosztowi: `AlgorithmAgreementPropertyTest`. Sprawdza też, że A*
  zdejmuje łącznie mniej węzłów niż Dijkstra.
- Wyrocznia: nasza Dijkstra równa się `gds.shortestPath.dijkstra` dla wszystkich 306 uporządkowanych par węzłów mini sieci, dla obu
  profili: `GdsOracleIntegrationTest`.
- Jeszcze nie zrobione: uruchomienie na prawdziwym grafie Gdańska (potrzebny loader Neo4j do pamięci, F3) i benchmark (F5).

## Odrzucone alternatywy
- Kopiec z `decrease-key`: więcej kodu, brak dużego zysku przy tym rozmiarze. Do powtórnej oceny, jeśli benchmark pokaże, że
  dominuje koszt kolejki.
- A* dwukierunkowy ze zrównoważonymi potencjałami (Ikeda i in.): warunek stopu to wtedy prosty test „spotkania”, ale wymaga dowodu o
  kosztach zredukowanych; reguła Pohla z jawnym `mu` jest łatwiejsza do obrony.
- A* z GDS jako wyrocznia: jego heurystyka to odległość geograficzna w metrach, a nasze wagi są w sekundach.

## Pytania kontrolne
<details><summary>1. Dlaczego Dijkstra wymaga kosztów nieujemnych?</summary>

Dowód ostateczności opiera się na tym, że wydłużenie ścieżki nigdy jej nie tanieje. Przy ujemnym łuku zdjęty już węzeł mógłby
zostać później osiągnięty taniej przez węzeł zdjęty po nim, więc zdjęte `dist` nie byłoby ostateczne.
</details>

<details><summary>2. Czym jest „leniwe usuwanie” i ile kosztuje?</summary>

Zamiast obniżać klucz wewnątrz kopca, wkładamy kolejny wpis i pomijamy nieaktualny po zdjęciu (`settled[u]`). Kolejka może
zawierać do jednego wpisu na relaksację, czyli do `m + 1`, ale każda operacja zostaje `O(log m)`.
</details>

<details><summary>3. Co się stanie, jeśli heurystyka przeszacuje koszt?</summary>

A* może zdjąć cel gorszą drogą, bo węzły lepszej drogi dostały zawyżone klucze. Wynik to poprawna, ale nieoptymalna ścieżka. Zob.
`OverestimatingHeuristicTest` (6 wobec 11).
</details>

<details><summary>4. Dlaczego heurystyka haversine / prędkość maksymalna jest spójna, a nie tylko dopuszczalna?</summary>

Odległość haversine spełnia nierówność trójkąta, więc `d(u,t) <= d(u,v) + d(v,t)`. Łuk kosztuje co najmniej `d(u,v)/maxSpeed`
(jego długość to co najmniej linia prosta, a prędkość co najwyżej `maxSpeed`). Stąd `h(u) <= koszt(u,v) + h(v)`.
</details>

<details><summary>5. Dlaczego zwykły A* może nie otwierać ponownie zdjętych węzłów?</summary>

Przy spójnej heurystyce koszty zredukowane są nieujemne, a A* jest Dijkstrą na nich, więc zdjęte węzły są ostateczne. Przy samej
dopuszczalnej heurystyce nie byłoby to gwarantowane.
</details>

<details><summary>6. Dlaczego „stop, gdy przeszukiwania się spotkają” jest błędne w wyszukiwaniu dwukierunkowym i jaka reguła jest poprawna?</summary>

Pierwsze spotkanie daje tylko ścieżkę, nie najlepszą; front po drugiej stronie może właśnie domykać tańszą. Poprawnie: trzymaj
najlepsze `mu` i zatrzymaj się dopiero, gdy najmniejszy klucz kolejki któregoś przeszukiwania osiągnie `mu`.
</details>

<details><summary>7. Jak składana jest ścieżka w przypadku dwukierunkowym?</summary>

`mu` jest związane z konkretnym łukiem (`meetArc`). Drzewo w przód daje drogę od startu do jego początku, drzewo wstecz od jego końca
do celu. Zwracany koszt to suma faktycznie zwróconych łuków, więc błąd nie ukryje się za zapisanym `mu`.
</details>

<details><summary>8. A* odwiedza mniej węzłów niż Dijkstra. Czy zawsze jest szybszy czasowo?</summary>

Niekoniecznie. Każda relaksacja liczy też haversine (funkcje trygonometryczne), a alokacja tablic na zapytanie jest taka sama.
Benchmark w F5 mierzy zarówno zdjęte węzły, jak i czas.
</details>

<details><summary>9. Dlaczego wyszukiwanie w Neo4j przegrywa z pamięciowym i po co nadal używamy Neo4j?</summary>

Skakanie po wskaźnikach i podróż do bazy przy każdym rozwinięciu kosztują dużo więcej niż przeglądanie tablic. Neo4j jest źródłem
prawdy o grafie, służy do wyszukiwania przestrzennego (najbliższy węzeł) i jako wyrocznia GDS; CSR w pamięci to szybka kopia.
</details>
