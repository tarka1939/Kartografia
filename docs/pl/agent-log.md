# Dziennik agenta

## 2026-11-08: Repozytorium git i GitHub
- Autor zapytał, dlaczego nie ma repozytorium, i polecił utworzyć oba. Zaniechanie było moje: plan F0 zawierał `git init`, nigdy go nie wykonałem i raportowałem „nic nie zatwierdzone”, nie zaznaczając, że to luka. Utworzono lokalne repozytorium git i prywatne repozytorium GitHub oraz wypchnięto F0–F4 jako osobne commity. Prywatne, bo autor nie wskazał; można je później upublicznić.
- CI: workflow jest widoczny jako aktywny, ale ok. 10 minut po wypchnięciu `gh run list` nadal nie pokazywało żadnego uruchomienia. Nie ustaliłem dlaczego (najpierw sprawdzić ustawienia Actions lub rozliczenia konta). CI nadal więc nigdy się nie uruchomiło.

## 2026-11-08: F4 frontend
- Zrobione: ADR-0005, specyfikacja i zadania F4; `RoutingApi` (tylko kody błędów, nigdy komunikaty), `RouteSession` (kolejność kliknięć, `switchMap`, więc liczy się tylko ostatnie żądanie), `MapView` (Leaflet, kafelki OSM, GeoJSON `[lon, lat]` zamieniany dla Leaflet), panel statystyk, tłumaczenia PL/EN każdego napisu w interfejsie i każdego kodu błędu API, proxy deweloperskie `/api` do `localhost:8080`.
- Testy napisane najpierw (nie kompilowały się przed kodem). Wynik: 28 testów frontendu zielonych, w tym zgodność kluczy obu słowników, tłumaczenie każdego kodu błędu API i ponowne tłumaczenie widocznego błędu po zmianie języka.
- Sprawdzenie, czy testy mają zęby: po zamianie lat i lon w polilinii padł 1 test; z `mergeMap` zamiast `switchMap` padł test nieaktualnej odpowiedzi. Obie mutacje cofnięto.
- Sprawdzenie w przeglądarce z prawdziwym backendem (panel przeglądarki w aplikacji Claude): strona wczytała się i pobrała `/api/meta` przez proxy; trasa między dwoma klikniętymi punktami została narysowana ze znacznikami i panelem statystyk (21,86 km, 1 h 27 min, 55 067 odwiedzonych węzłów, 47,3 ms, start i cel przesunięte o 148 m i 143 m); przełączenie na PL przetłumaczyło interfejs; kliknięcie celu na morzu dało przetłumaczony komunikat „zbyt daleko od drogi”, a powrót do EN zmienił ten sam komunikat w miejscu.
- Błąd znaleziony w przeglądarce, nie przez testy jednostkowe: początkowe dopasowanie do granic uruchamiało się, zanim mapa miała prawdziwy rozmiar, i zostawiało mapę na zoomie 0 (widok świata). Naprawiono wywołaniem `invalidateSize()` przed `fitBounds`; po poprawce mapa otwiera się na zoomie 12 nad Gdańskiem. jsdom nie odtwarza tego zjawiska, więc nie ma na to testu jednostkowego.
- Niezrobione / niezweryfikowane: żadna inna przeglądarka; brak sprawdzenia układu na prawdziwym telefonie; publiczne kafelki OSM nadają się na demo, ale nie na publiczne wdrożenie (ADR-0005); dystanse mają kropkę dziesiętną w obu językach; `npm audit` zgłasza 16 umiarkowanych podatności w zależnościach narzędzi Angulara, czego nie badałem.
- Bramka: F4 nie ma bramki autora. F5 (benchmark) jest następne na polecenie autora.

## 2026-11-08: F3 API
- Zrobione: ADR-0004 oraz specyfikacja i zadania F3; `StronglyConnectedComponents` (iteracyjny Tarjan), `NodeSnapper`, `GraphStore`, `Neo4jGraphLoader`, `GraphPreloader` (pakiet graph); `RouteService`, `RouteController`, `MetaController`, `RouteGeometry`, model błędów (pakiet api); springdoc 2.8.17 dla OpenAPI. README dostało sekcje importu, uruchomienia i API (wcześniej wciąż pisało „F0 zrobione”).
- Testy napisane najpierw (82 błędy kompilacji, zanim powstał kod). Wynik: 105 testów backendu zielonych (32 nowe): składowe względem przeglądu osiągalności na 300 losowych grafach oraz cykl o 300 000 węzłów (bezpieczeństwo stosu), przyciąganie względem pełnego przeglądu, ręcznie policzone rozmiary składowych `mini.osm` (pieszo 13, rowerem 8 węzłów), geometria (łuki odwrócone, brak powielonych styków, trasa zerowej długości), kontrakt HTTP (wszystkie kody błędów, parametry bez rozróżniania wielkości liter, 503 przed załadowaniem, `/api/meta`, `/v3/api-docs`) oraz test Testcontainers, który importuje `mini.osm`, ładuje z Neo4j z powrotem i porównuje węzły i odcinki pole po polu, a potem wyznacza trasę na załadowanym grafie.
- Sprawdzenie, czy testy mają zęby: gdy geometria nigdy nie była odwracana, padły 2 testy; gdy przyciąganie szło do każdego węzła zamiast do największej składowej, padły 3. Obie mutacje cofnięto.
- Prawdziwy przebieg na grafie Gdańska w Neo4j (161 842 węzły, 219 362 odcinki): loader czytał go 8,3 s, a zbudowanie obu profili ze składowymi zajęło 0,6 s; sterta w użyciu tuż po załadowaniu 247 MB (górne ograniczenie: zawiera śmieci jeszcze niezebrane). Największa silnie spójna składowa: pieszo 159 388 z 161 842 węzłów (98,5%), rowerem 97 393 (60,2%). Udział rowerowy jest niski, bo wiele węzłów nie ma łuków rowerowych w ogóle (chodniki, schody), a jednokierunkowe ulice odcinają fragmenty; odrzuconych węzłów dalej nie badałem.
- Trzy prawdziwe trasy (rower Gdańsk Główny – Oliwa, pieszo Długi Targ – Politechnika, rower Wrzeszcz – Przymorze): Dijkstra, A* i A* dwukierunkowy zwróciły identyczny dystans i czas dla każdej (9 886,7 m / 2 434 s; 4 167,4 m / 3 024 s; 3 574,1 m / 951 s). Odwiedzone węzły, Dijkstra / A* / A* dwukierunkowy: 67 431 / 28 701 / 50 053; 33 265 / 7 606 / 12 307; 17 157 / 3 989 / 8 258. Tu A* odwiedza 2,3–4,3 razy mniej węzłów niż Dijkstra, a A* dwukierunkowy więcej niż A*; nie badałem dlaczego. To pojedyncze uruchomienia trzech par na zimnej JVM, a nie benchmark (F5), więc nie wynika z nich wniosek o szybkości.
- Decyzje, które autor może chcieć zmienić: przyciąganie to pełny przegląd, a nie indeks POINT w Neo4j (ADR-0004); kliknięcie na małej wyspie przenosi się do głównej sieci zamiast kończyć się błędem; brak CORS (F4 użyje proxy deweloperskiego).
- Niezrobione / niezweryfikowane: czas samego przyciągania i opóźnienie rozgrzanego żądania nie zostały zmierzone (czasy curl wahały się od 8 ms do 0,9 s i zawierają narzut połączenia, którego nie badałem); nieudane ładowanie przy starcie wymaga restartu; udział odrzuconych węzłów rowerowych nie został zbadany; nic nie jest zatwierdzone (commit).
- Bramka F3: ta faza nie ma bramki autora (bramki z handoffu to F1 i F2). F4 (frontend) jest następne na polecenie autora.

## 2026-11-08: Bramka F2 zaliczona
- Autor odpowiedział „Yes, start F3” na pytanie, czy przeczytał `explain/algo.md` i `cost.md` i odpowiedział na pytania kontrolne. Zapisano na słowo autora, z czatu. F2 zamknięte.

## 2026-11-08: F2 algorytmy
- Zrobione: `RoutingGraph` (CSR), `Profile`/`Heuristic` (pakiet cost), `Dijkstra`, `AStar`, `BidirectionalAStar` (pakiet algo), ADR-0003, `explain/algo.md` i `explain/cost.md`. Pakiety spłaszczone do `dev.kartografia.routing.{graph,cost,algo}`.
- Testy napisane najpierw (nie kompilowały się przed kodem). Wynik: 73 testy backendu zielone, w tym test właściwości na 1500 par ze stałym seedem (A* i A* dwukierunkowy równe Dijkstrze, poprawne ścieżki, „brak trasy” się zgadza) oraz wyrocznia GDS (nasza Dijkstra równa się `gds.shortestPath.dijkstra` dla wszystkich 306 par węzłów, oba profile, GDS 2.13 w Testcontainers).
- Sprawdzenie, czy testy mają zęby: tymczasowo zamieniłem warunek stopu A* dwukierunkowego na „stop, gdy przeszukiwania się pierwszy raz spotkają”. Test właściwości padł, ale mój pierwszy ręczny graf-pułapka nadal przechodził, bo przeszukiwanie wstecz widziało oba poprzedniki naraz. Przebudowałem pułapkę (0-1-3 = 101 wobec 0-2-4-3 = 4), potwierdziłem, że pada przy złej regule, i przywróciłem kod.
- Niezrobione / niezweryfikowane: brak uruchomienia na prawdziwym grafie Gdańska (potrzebny loader Neo4j do pamięci w F3); wyrocznia GDS sprawdza wyszukiwanie, nie budowę łuków (osobno pokrywa ją `RoutingGraphTest`); prędkości i współczynniki nawierzchni to założenia, nie pomiary; brak jeszcze liczb wydajności (F5).
- Bramka F2: czekamy, aż autor potwierdzi, że przeczytał `docs/pl/explain/algo.md` i `cost.md` i odpowiedział na pytania kontrolne.

## 2026-11-08: Bramka F1 zaliczona
- Autor odpowiedział „Yes, start F2” na pytanie, czy przeczytał `explain/importer.md` i odpowiedział na pytania kontrolne. Zapisano na słowo autora, z czatu. F1 zamknięte.

## 2026-11-08: F1 import
- Zrobione: spike biblioteki PBF (parallelpbf, ADR-0002), importer (czytniki, `WayClassifier`, `GraphBuilder`, `Neo4jGraphWriter`, `ImportRunner`), `mini.osm`, 34 testy backendu zielone (w tym 4 testy Testcontainers na prawdziwym Neo4j 5.26).
- Prawdziwy import bbox Gdańska (54.27,18.40,54.45,18.95) z `pomorskie-2026-11-08.osm.pbf`: 161 842 węzłów, 219 362 odcinków, 7 644 km odcinków, 117 650 dla rowerów, 218 462 dla pieszych, 9 029 jednokierunkowych dla rowerów, 0 odcinków o zerowej długości. Drugi import dał identyczne liczby.
- Testy napisano najpierw i nie kompilowały się przed implementacją; po niej przeszły przy pierwszym uruchomieniu.
- Błąd agenta i korekta: długie heredoki w powłoce dwa razy nie sparsowały się (nic nie zapisano), więc pliki powstały narzędziem do plików. Twierdzenie w explain („10× więcej węzłów”) nie miało pokrycia w danych i poprawiono je na zmierzone 413 tys. wobec 162 tys.
- Uzupełnienie: dodano `OsmPbfReaderRealDataTest` (box Wrzeszcza na prawdziwym wycinku; pomijany, gdy w `data/` nie ma PBF). Sprawdza spójność (końce odcinków są węzłami, geometria w boxie, długości > 0) oraz to, że dwa równoległe odczyty dają identyczny wynik. Przeszedł. To nie jest test z plikiem w repo, więc CI go pomija.
- Niezweryfikowane: liczb nie porównano z niezależnym narzędziem.
- Bramka F1: czekamy, aż autor potwierdzi, że przeczytał `docs/pl/explain/importer.md` i odpowiedział na pytania kontrolne.

## 2026-11-08: F0 szkielet
- Zrobione: struktura repo, backend (Spring Boot 3.5.16, Maven), frontend (Angular 21, PL/EN), Compose (Neo4j 5.26.32 + GDS 2.13.14), CI, ADR-0001.
- Błąd agenta i korekta: `ng new` z najnowszym CLI odmówiło uruchomienia na Node 24.14 (wymaga 24.15+); przełączono na CLI 21, które go obsługuje.
- Decyzje: Maven zamiast Gradle (jest zainstalowany); Leaflet jako rekomendowana biblioteka mapy; własny serwis i18n.
- Strefa autorska: OFF.
- Bramka F1/F2 (przeczytane explain/* i odpowiedzi na pytania kontrolne): jeszcze nie dotyczy.
