# Model kosztu i heurystyka

Kod: `backend/src/main/java/dev/kartografia/routing/cost/` (`Profile.java`, `Heuristic.java`). Decyzje: ADR-0003.

## Koszt łuku
`koszt = length_m / prędkość`, w sekundach. `prędkość = prędkość bazowa(profil, highway) * współczynnik nawierzchni`
(`Profile.speedMps`, `Profile.java`:51). Współczynniki nawierzchni są z przedziału (0, 1]: trudna nawierzchnia spowalnia, nic nie przyspiesza.

| Profil | Prędkości bazowe (km/h) | Maksimum |
|---|---|---|
| foot | 5 wszędzie, schody 3 | 5 |
| bike | cycleway 18; residential, tertiary, unclassified 16; living_street, service, secondary 14; primary, track 12; path 10; footway, pedestrian, bridleway, corridor 8; nieznane 12 | 18 |

Współczynniki nawierzchni dla roweru: utwardzona 1,0, paving_stones 0,9, compacted/fine_gravel 0,8, gravel 0,65,
sett/cobblestone/unpaved/dirt/grass 0,6, sand/mud 0,4. Pieszo: sand 0,6, mud 0,5, gravel/unpaved/grass 0,85, sett 0,95. Wszystkie
liczby to założenia, które sam wybrałem, a nie pomiary. Są w jednym miejscu i służą do dyskusji, nie do ślepego zaufania.

Kierunek: piesi mają oba kierunki na każdym odcinku; rowery tylko dozwolony kierunek na odcinkach jednokierunkowych
(`Profile.allowsBackward`, :41).

## Heurystyka
`h(a, b) = haversine(a, b) / maxSpeed(profil)` (`Heuristic.haversine`, `Heuristic.java`:26).

**Dopuszczalna.** Każda prawdziwa droga z `a` do `b` jest co najmniej tak długa jak linia prosta, a każdy łuk pokonujemy co najwyżej z
`maxSpeed`, więc jego czas to co najmniej `haversine / maxSpeed`.

**Spójna.** Dla łuku `u -> v`: `koszt(u,v) >= długość(u,v)/maxSpeed >= haversine(u,v)/maxSpeed`, a nierówność trójkąta daje
`haversine(u,t) <= haversine(u,v) + haversine(v,t)`. Po podzieleniu przez `maxSpeed`: `h(u) <= koszt(u,v) + h(v)`.

**Reguła, która utrzymuje to prawdziwym:** żadna prędkość nie może przekroczyć `maxSpeed`
(`ProfileTest.noSpeedExceedsTheProfileMaximum`, wszystkie wartości highway i nawierzchni), a długość łuku musi być co najmniej
linią prostą, co zachodzi, bo długości to sumy odległości haversine wzdłuż geometrii. Zapis kosztu jako „prędkość ze współczynnikami
<= 1” to to samo co „mnożnik >= 1” z handoffu.

**Co by to zepsuło:** bonus za zjazd, klasa szybsza niż `maxSpeed` albo koszty poniżej `długość / maxSpeed`. Każda taka zmiana musi
też podnieść `maxSpeed`, co osłabia heurystykę.

## Cel domyślny
Czas przejazdu (decyzja na starcie). Sam dystans to `prędkość = 1 m/s` dla każdego łuku i `maxSpeed = 1`; ten sam kod działa.

## Pytania kontrolne
<details><summary>1. Dlaczego dzielimy przez prędkość maksymalną, a nie średnią?</summary>

Dolne ograniczenie musi działać w najszybszym możliwym przypadku. Przy średniej łuk pokonywany szybciej niż średnio mógłby kosztować
mniej, niż obiecuje `h`, więc `h` przeszacowywałaby i A* mógłby zwrócić nieoptymalną trasę.
</details>

<details><summary>2. Współczynniki nawierzchni są 1,0 lub mniejsze. Co jeśli dodam bonus 1,1 za gładką ścieżkę rowerową?</summary>

Wtedy prędkość może przekroczyć bazową, więc łuk może kosztować mniej niż `długość / maxSpeed` dla tej bazy. Jeśli nie podniesiemy
`maxSpeed`, heurystyka przeszacowuje i A* traci optymalność. `ProfileTest` by padł.
</details>

<details><summary>3. Dlaczego linia prosta jest dolnym ograniczeniem kosztu prawdziwej trasy?</summary>

Na kuli odległość po wielkim kole to najkrótszy dystans między dwoma punktami. Geometria drogi to łamana między punktami, więc jest co
najmniej tak długa. Długość łuku liczymy jako haversine wzdłuż łamanej.
</details>

<details><summary>4. Jak model kosztu sprawia, że trasa rowerowa i piesza dla tych samych punktów się różnią?</summary>

Inne zbiory łuków (schody i chodniki nie są dla rowerów, jednokierunkowość wiąże tylko rowery) i inne prędkości dla klas dróg. Rower
może wybrać dłuższą ścieżkę rowerową zamiast krótszej drogi głównej.
</details>

<details><summary>5. Gdzie wyniki GraphHoppera różnią się od naszych i czy dostrajać model, żeby się zgadzały?</summary>

GraphHopper ma bogatsze reguły (zakazy skrętu, preferencje klas dróg, więcej tagów). Różnice są oczekiwane. Opisujemy je i nie
dostrajamy modelu pod zgodność, bo zgodność ukryłaby, co naprawdę robi każdy model.
</details>

<details><summary>6. Dlaczego heurystyka musi być symetryczna w wyszukiwaniu dwukierunkowym?</summary>

Przeszukiwanie wstecz potrzebuje dolnego ograniczenia kosztu od startu do węzła `v` i używa tej samej funkcji z zamienionymi
argumentami. Funkcja symetryczna (odległość po wielkim kole podzielona przez jedną stałą) sprawia, że `h(source, v)` nadaje się do tego.
</details>
