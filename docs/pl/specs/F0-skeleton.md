# F0 Szkielet: specyfikacja

## Cel
Budowalny, przetestowany szkielet repozytorium z Neo4j + GDS w Docker Compose i CI.

## Kryteria akceptacji
1. `docker compose up -d --wait` uruchamia Neo4j 5, a `RETURN gds.version()` działa.
2. `mvn -f backend verify` jest zielone (test dymny kontekstu Springa).
3. `npm --prefix frontend run build` i `npm --prefix frontend test -- --watch=false` są zielone.
4. Frontend działa po polsku i angielsku, z przełącznikiem języka i atrybucją OSM.
5. `scripts/check-docs-parity.sh` przechodzi (identyczne zestawy plików w `docs/pl` i `docs/en`).
6. Workflow CI uruchamia wszystko powyższe. ADR-0001 istnieje w obu językach.
