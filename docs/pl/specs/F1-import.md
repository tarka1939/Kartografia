# F1 Import: specyfikacja

## Cel
Zaimportować wycinek OSM do Neo4j jako graf do routingu: `(:Junction)-[:SEGMENT]->(:Junction)`.

## Model
- `:Junction {osm_id, lat, lon, location}`: węzeł OSM współdzielony przez co najmniej dwa miejsca w drogach albo koniec
  drogi (lub jej części przyciętej do bbox). Pośrednie węzły OSM NIE są węzłami grafu; trafiają do geometrii odcinka.
- `:SEGMENT {seg_id, osm_way_id, highway, surface, oneway, foot, bike, bike_oneway, length_m, geometry}`.
  Odcinek zawsze wskazuje kierunek dozwolony dla rowerów: `oneway=-1` normalizujemy, zamieniając końce i odwracając
  geometrię. `bike_oneway=true` oznacza, że rower może jechać tylko from -> to. Piesi ignorują jednokierunkowość.
  `geometry` to płaska tablica `[lat0, lon0, lat1, lon1, ...]` razem z oboma końcami.
- Ograniczenie unikalności na `Junction.osm_id`, indeks zakresowy na `SEGMENT.seg_id`, indeks punktowy na `Junction.location`.

## Zasady
- Lista uwzględnianych wartości `highway` i reguły dostępu są w ADR-0002. Zakazy skrętu są pomijane (udokumentowane ograniczenie).
- Drogi są przycinane do bounding boxa: droga wychodząca poza box jest cięta, a każdy ciąg co najmniej dwóch znanych węzłów zostaje.
- Reimport czyści graf i ładuje go ponownie, więc dwukrotne uruchomienie daje identyczne liczby.

## Kryteria akceptacji
1. Importer raportuje liczbę węzłów (junctions) i odcinków (segments) (log + `ImportReport`).
2. Testy jednostkowe na ręcznie zrobionym mini-pliku OSM (`mini.osm`) obejmują: skrzyżowania ze współdzielonych węzłów,
   węzły pośrednie w geometrii, `oneway=yes`, `oneway=-1`, `oneway:bicycle=no`, `cycleway=opposite*`, ronda,
   wykluczenie autostrad, wykluczenie `access=private`, schody i chodniki (bez rowerów), przycinanie do bbox, długości haversine.
3. Test integracyjny z Testcontainers importuje mini-plik dwa razy do Neo4j i dostaje identyczne liczby (18 węzłów, 16 odcinków).
4. Czytnik PBF jest sprawdzony na prawdziwym wycinku Pomorskie (bbox Gdańska), a liczby zapisane w dzienniku agenta.
5. Istnieje `docs/*/explain/importer.md` z pytaniami kontrolnymi (bramka: autor potwierdza w dzienniku agenta).
