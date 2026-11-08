# ADR-0002: Projekt importu

Status: zaakceptowany (2026-11-08)

## Biblioteka PBF (spike F1)
Kandydaci w Maven Central: `com.wolt.osm:parallelpbf` 0.3.1 i `org.openstreetmap.pbf:osmpbf` 1.8.0 (surowe klasy
protobuf; dense nodes dekodowalibyśmy sami). osm4j nie ma w Maven Central. **Wybrano: parallelpbf.**
Wynik spike'a na całym wycinku Pomorskie (118 MB, 2026-11-08): 13,2 mln węzłów, 1,73 mln dróg (438 801 z `highway`),
17 334 relacji, parsowanie w 5,2 s na 4 wątkach. Uwaga: callbacki działają na wielu wątkach, a bloki nie
przychodzą w kolejności pliku, więc używamy **dwóch przebiegów** i kolekcji bezpiecznych wątkowo:
przebieg 1 czyta drogi `highway`, przebieg 2 czyta tylko węzły przez nie wskazywane i leżące w bbox.

## Wycinek i bbox
`osmium` nie jest potrzebny: importer sam przycina do bbox. Plik danych to `data/pomorskie-2026-11-08.osm.pbf` (nie jest w repo).
Drogi są przycinane do bbox, zostają ciągi co najmniej dwóch znanych węzłów.

## Reguły dostępu (skrót)
- Wykluczone: motorway, motorway_link, trunk, trunk_link (zakaz dla pieszych i rowerów), construction, proposed, raceway oraz wszystko spoza listy poniżej.
- Uwzględnione: primary, secondary, tertiary (+ `_link`), unclassified, residential, living_street, service, track, path,
  footway, pedestrian, steps, cycleway, bridleway, corridor.
- Zablokowane dla obu: `access` w {no, private, customers, delivery, agricultural, forestry, military}, chyba że `foot`/`bicycle`
  mówi yes/designated/permissive/official dla danego środka. `foot=no` / `bicycle=no` blokują dany środek.
- Rower domyślnie niedozwolony na: footway, pedestrian, steps, bridleway, corridor, chyba że `bicycle` = yes/designated/permissive.
  **Schody: bez rowerów (decyzja).**
- Pieszo wolno po wszystkich uwzględnionych drogach, o ile nie zablokowano wyżej (ścieżki rowerowe też, chyba że `foot=no`).
- Jednokierunkowość dla rowerów: `oneway` w {yes, true, 1}, `oneway=-1|reverse` (normalizowane) lub `junction=roundabout`;
  zmiana na dwukierunkową przez `oneway:bicycle=no` albo `cycleway*` zawierające `opposite`. `oneway:bicycle=yes` wymusza jednokierunkowość.
  Piesi: zawsze dwukierunkowo.

## Reimport
Wyczyść i załaduj (idempotentne z konstrukcji), paczkami po 5000 wierszy.

## Konsekwencje
Zużycie pamięci rośnie z bbox. Zakazy skrętu są pomijane. Wykorzystanie innych tagów jest poza zakresem.
