# F5 Benchmark: specyfikacja

Cel: powtarzalny pomiar Dijkstry, A*, A* dwukierunkowego, Dijkstry z GDS (a w etapie B GraphHoppera) na prawdziwym grafie Gdańska,
z opisaną metodą. Decyzje: ADR-0006.

## Kryteria akceptacji
1. Losowanie par jest deterministyczne dla ziarna, bierze tylko z największej silnie spójnej składowej, wypełnia każdy przedział odległości
   żądaną liczbą par i głośno zawodzi, gdy przedziału nie da się wypełnić.
2. Mediana i 95. percentyl (najbliższa ranga) są poprawne na ręcznie policzonych próbkach, także dla parzystej liczby i pojedynczej wartości.
3. Runner przerywa z komunikatem wskazującym parę i silniki, gdy dwa silniki różnią się kosztem; trzy własne algorytmy zgadzają się na
   każdej wylosowanej parze sieci mini.
4. Protokół (przebiegi rozgrzewki, przebiegi pomiarowe, obracana kolejność silników, mediana na parę) jest pokryty testem z silnikiem
   udającym, który zapisuje sekwencję wywołań.
5. Silnik GDS zwraca ten sam koszt co nasza Dijkstra na sieci mini (Testcontainers) i potem usuwa swoją projekcję.
6. Raporty: tabela markdown, wykres SVG (poprawny XML, słupki uporządkowane według wartości) i JSON powstają z obiektu wyników; blok
   README między znacznikami jest podmieniany w miejscu i nic poza nim się nie zmienia.
7. `bash bench/run.sh` uruchamia całość na grafie Gdańska dla obu profili i zapisuje `bench/results/<profil>/`.
8. Prawdziwy przebieg jest opisany w dzienniku agenta z liczbami, sprzętem i tym, czego nie kontrolowano; podane jest samo przyciąganie
   i czas rozgrzanego żądania od początku do końca (otwarte od F3).
9. Etap B: GraphHopper 11.1 jako dwa silniki (elastyczny i z hierarchiami kontrakcji) w tabelach czasu oraz tabela porównawcza jego dystansu i czasu z naszymi w każdym przedziale (mediana, 5. do 95. percentyl, pary bez trasy); czyste statystyki porównania pokrywają ręcznie policzone testy, a silnik test integracyjny na sieci mini.

## Definicja ukończenia
`mvn -f backend verify` zielone z nowymi testami; `bash bench/run.sh` kończy się ze zgodnością wszystkich silników; tabele i wykres w obu
README pochodzą z tego przebiegu; punkty 1 do 6 pokryte nazwanymi testami; punkt 8 zapisany.
