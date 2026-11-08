# ADR-0005: Frontend (mapa, stan, błędy)

Status: przyjęty (F4). Opiera się na ADR-0001 (Angular, Leaflet, własne i18n) i ADR-0004 (kontrakt API).

## Decyzje
1. **Leaflet 1.9 z kafelkami rastrowymi OpenStreetMap.** Wystarcza na linię GeoJSON, dwa znaczniki i kliknięcia; wymaga dużo mniej
   konfiguracji niż MapLibre GL. Publiczny serwer kafelków OSM jest akceptowalny do rozwoju i demo o małym ruchu; publiczne wdrożenie musi
   przejść na dostawcę kafelków, którego warunki na to pozwalają. Atrybucję pokazuje kontrolka Leaflet i stopka strony.
2. **Jeden serwis `RouteSession` trzyma stan** (start, cel, profil, algorytm, wynik, błąd, ładowanie) jako sygnały; mapa i panel tylko go
   czytają. Kolejność kliknięć: pierwsze ustawia start, drugie cel i pobiera trasę, trzecie zaczyna od nowa. Zmiana profilu lub algorytmu
   pobiera trasę ponownie, gdy oba punkty są ustawione.
3. **Liczy się tylko ostatnie żądanie.** Żądania idą przez `switchMap`, więc wolna odpowiedź na starsze kliknięcie nie nadpisze nowszej trasy.
4. **Błędy to kody, tłumaczone przy renderowaniu.** API wysyła `code`; panel pokazuje `error.<CODE>` ze słownika, `error.NETWORK`, gdy nie ma
   połączenia z serwerem, i `error.UNKNOWN` dla kodu nieznanego frontendowi. Tłumaczenie dzieje się przy renderowaniu, więc zmiana języka
   zmienia błąd już widoczny na ekranie. Angielski `message` z API nigdy nie jest pokazywany.
5. **Proxy deweloperskie, bez CORS.** `ng serve` przekazuje `/api` do `localhost:8080` (`proxy.conf.json`). Sposób wspólnego serwowania obu
   części na produkcji nie jest ustalony i leży poza zakresem projektu.
6. **Widok początkowy** dopasowuje granice z `/api/meta`; gdy API nie działa, używany jest stały widok Gdańska i pokazywany jest błąd.

## Niezweryfikowane
Zachowanie w przeglądarkach innych niż ta użyta w sprawdzeniu F4; testy jednostkowe działają w jsdom, gdzie układ Leaflet nie jest prawdziwy.
