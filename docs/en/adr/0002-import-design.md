# ADR-0002: Import design

Status: accepted (2026-11-08)

## PBF library (F1 spike)
Candidates on Maven Central: `com.wolt.osm:parallelpbf` 0.3.1 and `org.openstreetmap.pbf:osmpbf` 1.8.0 (raw protobuf
classes; we would decode dense nodes ourselves). osm4j is not on Maven Central. **Chosen: parallelpbf.**
Spike result on the whole Pomorskie extract (118 MB, 2026-11-08): 13.2 M nodes, 1.73 M ways (438 801 with `highway`),
17 334 relations, parsed in 5.2 s with 4 threads. Caveat: callbacks run on several threads and blocks are not
delivered in file order, so we use **two passes** and thread-safe collections:
pass 1 reads highway ways, pass 2 reads only the nodes those ways reference and that lie inside the bbox.

## Extract and bbox
No `osmium` is needed: the importer clips by bbox itself. The data file is `data/pomorskie-2026-11-08.osm.pbf` (not committed).
Ways are clipped to the bbox, keeping runs of at least two known nodes.

## Access rules (summary)
- Excluded highways: motorway, motorway_link, trunk, trunk_link (no foot, no bike), construction, proposed, raceway, and anything else not listed below.
- Included: primary, secondary, tertiary (+ `_link`), unclassified, residential, living_street, service, track, path,
  footway, pedestrian, steps, cycleway, bridleway, corridor.
- Blocked for both: `access` in {no, private, customers, delivery, agricultural, forestry, military} unless `foot`/`bicycle`
  says yes/designated/permissive/official for that mode. `foot=no` / `bicycle=no` block that mode.
- Bike not allowed by default on: footway, pedestrian, steps, bridleway, corridor, unless `bicycle` = yes/designated/permissive.
  **Steps: no bikes (decision).**
- Foot allowed on all included highways except as blocked above (cycleways included unless `foot=no`).
- One-way for bikes: `oneway` in {yes, true, 1}, `oneway=-1|reverse` (normalised), or `junction=roundabout`; overridden to
  two-way by `oneway:bicycle=no` or `cycleway*` containing `opposite`. `oneway:bicycle=yes` forces one-way.
  Pedestrians: always two-way.

## Reimport
Clear and load (idempotent by construction), in batches of 5000 rows.

## Consequences
Memory use grows with the bbox. Turn restrictions are ignored. Heavy use of tags beyond those above is out of scope.
