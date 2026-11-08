# F4 Frontend: specyfikacja

Cel: dwujęzyczna (PL/EN) strona z mapą, na której użytkownik klika start i cel, wybiera profil i algorytm i widzi trasę oraz statystyki.
Decyzje: ADR-0005.

## Kryteria akceptacji
1. Mapa z kafelkami OSM i atrybucją; widok początkowy dopasowany do granic z `/api/meta`.
2. Kolejność kliknięć: start, cel (pobranie trasy), trzecie kliknięcie zaczyna od nowa; przycisk Wyczyść resetuje.
3. Trasa jest rysowana ze współrzędnych GeoJSON `[lon, lat]` (poprawnie zamienionych dla Leaflet), ze znacznikami startu i celu w przyciągniętych punktach.
4. Wybór profilu (pieszo/rower) i algorytmu; zmiana któregokolwiek pobiera trasę ponownie, gdy oba punkty są ustawione.
5. Panel statystyk: dystans (m poniżej 1 km, inaczej km), czas (min), odwiedzone węzły, czas wyszukiwania (ms), odległości przyciągnięcia.
6. Każdy kod błędu API ma komunikat PL i EN; brak połączenia i nieznane kody są obsłużone; zmiana języka aktualizuje już pokazany komunikat.
7. Wolna odpowiedź na starsze żądanie nigdy nie nadpisuje nowszego.
8. Cały tekst interfejsu istnieje w obu językach (test zgodności kluczy); `npm run build` i `npm test` przechodzą.
9. Ręczne sprawdzenie z prawdziwym backendem w przeglądarce: kliknięcie, narysowana trasa, zmiana języka, przypadek błędu. Zapisane w dzienniku agenta.

## Definicja ukończenia
`npm --prefix frontend run build` i `npm --prefix frontend test -- --watch=false` zielone; punkty 2–7 pokrywają nazwane testy; punkt 9 zapisany.
