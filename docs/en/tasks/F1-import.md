# F1 Import: tasks

- [x] Download the Pomorskie extract (118 MB, 2026-11-08), spike the PBF library, ADR-0002
- [x] Hand-made `mini.osm` and failing tests (way classifier, graph builder, Neo4j import)
- [x] `OsmXmlReader` (tests) and `OsmPbfReader` (parallelpbf, two passes), bbox clipping
- [x] `WayClassifier`: access and one-way rules
- [x] `GraphBuilder`: junctions, segments, geometry, haversine length
- [x] `Neo4jGraphWriter`: constraints and indexes, clear and load, `ImportReport`
- [x] Import command (`--import.file`, `--import.bbox`), run on Gdańsk: 161 842 junctions, 219 362 segments, identical on reimport
- [x] `docs/*/explain/importer.md` with review questions; agent-log entry
- [ ] Gate: the author confirms in `agent-log.md` that `explain/importer.md` was read and the questions answered
