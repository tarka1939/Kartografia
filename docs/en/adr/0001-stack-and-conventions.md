# ADR-0001: Stack and conventions

Status: accepted (2026-11-08)

## Context
Student micro-project and portfolio piece: bike and foot routing on an OSM graph in Neo4j with custom
Dijkstra / A* / bidirectional A*. The author already has a portfolio site on Angular + Spring Boot.

## Decisions
- **Backend:** Spring Boot 3.5.16, Java 21 target (built on JDK 25), **Maven** (Gradle is not installed; Maven is).
- **Frontend:** Angular 21 (CLI 21 is the newest major that supports the local Node 24.14).
  Own tiny signal-based i18n service instead of a library (fewer dependencies, easy to explain).
- **Database:** Neo4j 5.26 Community with Graph Data Science 2.13 (verified: `gds.version()` = 2.13.14) as an oracle.
- **Map library:** Leaflet (decided in F4 ADR if changed). Simpler than MapLibre GL, enough for GeoJSON routes on raster tiles.
- **Default cost:** travel time. A* heuristic = haversine distance / maximum profile speed; cost multipliers must be >= 1.
- **Language policy:** documentation exists in Polish and English (`docs/pl`, `docs/en`, same file set, checked by
  `scripts/check-docs-parity.sh` in CI); the web UI has PL/EN; code, comments, identifiers and commit messages are English.
- **Author zone:** OFF; the agent implements core modules and writes `docs/*/explain/` with review questions.

## Consequences
CI fails if the PL and EN doc trees diverge. Every doc is written twice and must stay in sync.
