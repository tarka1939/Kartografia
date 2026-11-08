# F1 Import: zadania

- [x] Pobranie wycinka Pomorskie (118 MB, 2026-11-08), spike biblioteki PBF, ADR-0002
- [x] Ręczny `mini.osm` i testy, które najpierw nie przechodzą (klasyfikator dróg, builder grafu, import do Neo4j)
- [x] `OsmXmlReader` (testy) i `OsmPbfReader` (parallelpbf, dwa przebiegi), przycinanie do bbox
- [x] `WayClassifier`: reguły dostępu i jednokierunkowości
- [x] `GraphBuilder`: węzły, odcinki, geometria, długość haversine
- [x] `Neo4jGraphWriter`: ograniczenia i indeksy, wyczyść i załaduj, `ImportReport`
- [x] Komenda importu (`--import.file`, `--import.bbox`), uruchomienie na Gdańsku: 161 842 węzłów, 219 362 odcinków, tyle samo po reimporcie
- [x] `docs/*/explain/importer.md` z pytaniami kontrolnymi; wpis w dzienniku agenta
- [ ] Bramka: autor potwierdza w `agent-log.md`, że przeczytał `explain/importer.md` i odpowiedział na pytania
