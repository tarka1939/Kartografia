# F1 Import: spec

## Goal
Import an OSM extract into Neo4j as a routable graph: `(:Junction)-[:SEGMENT]->(:Junction)`.

## Model
- `:Junction {osm_id, lat, lon, location}`: an OSM node shared by two or more way positions, or the end of a way
  (or of a bbox-clipped part of a way). Intermediate OSM nodes are NOT graph nodes; they live in the segment geometry.
- `:SEGMENT {seg_id, osm_way_id, highway, surface, oneway, foot, bike, bike_oneway, length_m, geometry}`.
  A segment always points in its allowed direction for bikes: `oneway=-1` is normalised by swapping endpoints and
  reversing the geometry. `bike_oneway=true` means bikes may only ride from -> to. Pedestrians ignore one-way rules.
  `geometry` is a flat `[lat0, lon0, lat1, lon1, ...]` array including both endpoints.
- Unique constraint on `Junction.osm_id`, range index on `SEGMENT.seg_id`, point index on `Junction.location`.

## Rules
- Included `highway` values and access rules are listed in ADR-0002. Turn restrictions are ignored (documented limitation).
- Ways are clipped to the bounding box: a way leaving the box is cut, and every run of at least two known nodes is kept.
- Reimport clears the graph and loads it again, so running it twice gives identical counts.

## Acceptance criteria
1. The importer reports the number of junctions and segments (log + `ImportReport`).
2. Unit tests on a hand-made mini OSM file (`mini.osm`) cover: shared-node junctions, intermediate nodes in geometry,
   `oneway=yes`, `oneway=-1`, `oneway:bicycle=no`, `cycleway=opposite*`, roundabouts, motorway exclusion,
   `access=private` exclusion, steps and footways (no bikes), bbox clipping, haversine lengths.
3. A Testcontainers integration test imports the mini file twice into Neo4j and gets identical counts (18 junctions, 16 segments).
4. The PBF reader is checked on the real Pomorskie extract (Gdańsk bbox) and the counts are logged in the agent log.
5. `docs/*/explain/importer.md` exists with review questions (gate: the author confirms in the agent log).
