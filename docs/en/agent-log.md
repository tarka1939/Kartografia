# Agent log

## 2026-11-08: Git and GitHub repository
- The author asked why there was no repository and told me to create both. The omission was mine: the F0 plan listed `git init`, I never did it, and I reported "nothing committed" without flagging it as a gap. Created the local git repository and a private GitHub repository, and pushed F0 to F4 as separate commits. Private because the author did not say; it can be made public later.
- CI: the workflow is listed as active, but about 10 minutes after the push `gh run list` still showed no run. I did not find out why (Actions settings or billing for the account are the first things to check). CI has therefore still never run.

## 2026-11-08: F4 frontend
- Done: ADR-0005, F4 spec and tasks; `RoutingApi` (error codes only, never messages), `RouteSession` (click sequence, `switchMap` so only the latest request counts), `MapView` (Leaflet, OSM tiles, GeoJSON `[lon, lat]` swapped for Leaflet), statistics panel, PL/EN translations for every UI string and every API error code, dev proxy `/api` to `localhost:8080`.
- Tests written first (they did not compile before the code). Result: 28 frontend tests green, including key parity of both dictionaries, a translation for every API error code, and re-translation of a visible error on language switch.
- Tests-have-teeth check: with lat and lon swapped in the polyline, 1 test failed; with `mergeMap` instead of `switchMap`, the stale-response test failed. Both reverted.
- Browser check against the real backend (Claude app browser pane): the page loaded and called `/api/meta` through the proxy; a route between two clicked points was drawn with both markers and a statistics panel (21.86 km, 1 h 27 min, 55 067 nodes settled, 47.3 ms, start and end moved by 148 m and 143 m); switching to PL translated the UI; clicking the destination in the sea gave the translated "too far from any road" message, and switching back to EN changed that same message in place.
- Bug found in the browser, not by unit tests: the initial fit-to-bounds ran before the map had its real size, leaving the map at zoom 0 (world view). Fixed by calling `invalidateSize()` before `fitBounds`; after the fix the map opens at zoom 12 on Gdańsk. jsdom cannot reproduce this, so there is no unit test for it.
- Not done / not verified: no other browser tried; no responsive-layout check on a real phone; OSM public tiles are fine for a demo but not for a public deployment (ADR-0005); distances use a dot decimal separator in both languages; `npm audit` reports 16 moderate vulnerabilities in the Angular tooling dependencies, which I did not look into.
- Gate: no author gate for F4. F5 (benchmark) is next on the author's go.

## 2026-11-08: F3 API
- Done: ADR-0004 and the F3 spec and tasks; `StronglyConnectedComponents` (iterative Tarjan), `NodeSnapper`, `GraphStore`, `Neo4jGraphLoader`, `GraphPreloader` (graph package); `RouteService`, `RouteController`, `MetaController`, `RouteGeometry`, error model (api package); springdoc 2.8.17 for OpenAPI. README gained import, serve and API sections (it still said "F0 done" before).
- Tests written first (82 compile errors before the code existed). Result: 105 backend tests green (32 new): components against brute-force reachability on 300 random graphs plus a 300 000-node cycle (stack safety), snapping against a brute-force scan, hand-counted component sizes of `mini.osm` (foot 13, bike 8 nodes), geometry (reversed arcs, no duplicated joints, zero-length route), the HTTP contract (all error codes, case-insensitive parameters, 503 before load, `/api/meta`, `/v3/api-docs`), and a Testcontainers test that imports `mini.osm`, loads it back from Neo4j, and compares junctions and segments field by field, then routes on the loaded graph.
- Tests-have-teeth check: with the geometry never reversed, 2 tests failed; with snapping to every node instead of the largest component, 3 failed. Both mutations were reverted.
- Real run on the Gdańsk graph in Neo4j (161 842 junctions, 219 362 segments): the loader read it in 8.3 s and building both profiles with components took 0.6 s; heap in use right after load 247 MB (an upper bound: it includes garbage not yet collected). Largest strongly connected component: foot 159 388 of 161 842 nodes (98.5%), bike 97 393 (60.2%). The bike share is low because many junctions have no bike arcs at all (footways, steps) and one-ways cut off pieces; I did not examine the discarded nodes further.
- Three real routes (bike Gdańsk Główny to Oliwa, foot Długi Targ to Politechnika, bike Wrzeszcz to Przymorze): Dijkstra, A* and bidirectional A* returned identical distance and duration for each (9 886.7 m / 2 434 s; 4 167.4 m / 3 024 s; 3 574.1 m / 951 s). Settled nodes, Dijkstra / A* / bidirectional A*: 67 431 / 28 701 / 50 053; 33 265 / 7 606 / 12 307; 17 157 / 3 989 / 8 258. So here A* settles 2.3 to 4.3 times fewer nodes than Dijkstra and bidirectional A* settles more than A*; I have not investigated why. These are single cold-JVM runs of three pairs, not a benchmark (F5), so no speed conclusion follows.
- Decisions the author may want to revisit: snapping is a brute-force scan, not the Neo4j point index (ADR-0004); a click on a small island moves to the main network instead of failing; no CORS (F4 uses a dev proxy).
- Not done / not verified: snapping time alone and warmed-up request latency were not measured (the curl wall times varied from 8 ms to 0.9 s and include connection overhead I did not investigate); a failed load at startup needs a restart; the bike discarded share was not inspected; nothing committed.
- Gate F3: no author gate for this phase (the handoff gates are F1 and F2). F4 (frontend) is next on the author's go.

## 2026-11-08: Gate F2 passed
- The author answered "Yes, start F3" to the question whether `explain/algo.md` and `cost.md` were read and their review questions answered. Recorded here on the author's word, in chat. F2 is closed.

## 2026-11-08: F2 algorithms
- Done: `RoutingGraph` (CSR), `Profile`/`Heuristic` (cost package), `Dijkstra`, `AStar`, `BidirectionalAStar` (algo package), ADR-0003, `explain/algo.md` and `explain/cost.md`. Packages flattened to `dev.kartografia.routing.{graph,cost,algo}`.
- Tests written first (they did not compile before the code existed). Result: 73 backend tests green, including the 1500-pair seeded property test (A* and bidirectional A* equal Dijkstra, valid paths, "no path" agrees) and the GDS oracle (our Dijkstra equals `gds.shortestPath.dijkstra` for all 306 junction pairs, both profiles, GDS 2.13 in Testcontainers).
- Tests-have-teeth check: I temporarily replaced the bidirectional stop rule with "stop when the searches first meet". The property test failed, but my first hand-made trap graph still passed because the backward search saw both predecessors at once. I rebuilt the trap (0-1-3 = 101 vs 0-2-4-3 = 4), confirmed it fails under the broken rule, and restored the code.
- Not done / not verified: no run on the real Gdańsk graph yet (needs the Neo4j-to-memory loader in F3); the GDS oracle checks the search, not the arc construction (covered separately by `RoutingGraphTest`); speeds and surface factors are assumptions, not measurements; no performance numbers yet (F5).
- Gate F2: waiting for the author to confirm `docs/en/explain/algo.md` and `cost.md` were read and the review questions answered.

## 2026-11-08: Gate F1 passed
- The author answered "Yes, start F2" to the question whether `explain/importer.md` was read and its review questions answered. Recorded here on the author's word, in chat. F1 is closed.

## 2026-11-08: F1 import
- Done: PBF library spike (parallelpbf, ADR-0002), importer (readers, `WayClassifier`, `GraphBuilder`, `Neo4jGraphWriter`, `ImportRunner`), `mini.osm`, 34 backend tests green (incl. 4 Testcontainers tests against real Neo4j 5.26).
- Real run on the Gdańsk bbox (54.27,18.40,54.45,18.95) from `pomorskie-2026-11-08.osm.pbf`: 161 842 junctions, 219 362 segments, 7 644 km of segments, 117 650 bikeable, 218 462 walkable, 9 029 bike one-way, 0 zero-length segments. A second import gave identical counts.
- Tests were written first and failed to compile before the implementation existed; they passed on the first run afterwards.
- Agent mistake and correction: long shell heredocs failed to parse twice (nothing was written), so files were created with the file tool. An explain claim ("10× more nodes") was not backed by data and was corrected to the measured 413 k vs 162 k.
- Follow-up: added `OsmPbfReaderRealDataTest` (Wrzeszcz box on the real extract; skipped if `data/` has no PBF). It checks consistency (endpoints are junctions, geometry inside the box, lengths > 0) and that two parallel reads give identical results. It passed. It is not a fixture test, so CI skips it.
- Not verified: counts were not compared with an independent tool.
- Gate F1: waiting for the author to confirm that `docs/en/explain/importer.md` was read and the review questions answered.

## 2026-11-08: F0 skeleton
- Done: repo layout, backend (Spring Boot 3.5.16, Maven), frontend (Angular 21, PL/EN), Compose (Neo4j 5.26.32 + GDS 2.13.14), CI, ADR-0001.
- Agent mistake and correction: `ng new` with the latest CLI refused to run on Node 24.14 (needs 24.15+); switched to CLI 21, which supports it.
- Decisions: Maven over Gradle (installed locally); Leaflet recommended for the map; own i18n service.
- Author zone: OFF.
- Gate F1/F2 (explain/* read and review questions answered): not yet applicable.
