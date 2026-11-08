# F0 Skeleton: spec

## Goal
A buildable, tested repository skeleton with Neo4j + GDS in Docker Compose and CI.

## Acceptance criteria
1. `docker compose up -d --wait` starts Neo4j 5 and `RETURN gds.version()` succeeds.
2. `mvn -f backend verify` is green (Spring context smoke test).
3. `npm --prefix frontend run build` and `npm --prefix frontend test -- --watch=false` are green.
4. The frontend renders in PL and EN with a language switcher and an OSM attribution.
5. `scripts/check-docs-parity.sh` passes (identical file sets in `docs/pl` and `docs/en`).
6. CI workflow runs all of the above. ADR-0001 exists in both languages.
