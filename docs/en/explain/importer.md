# Importer: how it works and how to defend it

Code: `backend/src/main/java/dev/kartografia/routing/importer/`. Rules and decisions: ADR-0002.

## Pipeline
OSM file → `OsmReader` → `OsmData` → `GraphBuilder` → `ImportedGraph` → `Neo4jGraphWriter` → Neo4j.

| Step | What happens | Where |
|---|---|---|
| 1. Read | PBF is read in two passes: ways first (only routable ones, collecting node ids), then only the needed nodes inside the bbox. XML (tests) is read in one pass. | `OsmPbfReader.read` (:29), `OsmXmlReader.read` (:20) |
| 2. Classify | Tags → foot / bike / bike one-way / reversed. | `WayClassifier.classify` (:34), `bikeDirection` (:56), `bikesMayGoAgainstTraffic` (:66) |
| 3. Clip | A way is cut into runs of nodes known to be inside the bbox; runs with fewer than 2 nodes are dropped. | `GraphBuilder.clip` (:60) |
| 4. Count | `uses[id]` = number of positions where node `id` appears over all pieces. | `GraphBuilder.build` (:36) |
| 5. Cut | A node is a cut point if it appears 2+ times or ends a piece (`isCut`, :47). Each part between cut points is a segment; intermediate nodes go into the geometry. | `GraphBuilder.build` (:47), `segment` (:82) |
| 6. Normalise | `oneway=-1` flips endpoints and geometry (:96), so `from → to` is always the allowed bike direction. | `GraphBuilder.segment` |
| 7. Store | Create constraint and indexes, delete the old graph, load in batches of 5000, read counts back. | `Neo4jGraphWriter.replaceGraph` (:24), `createSchema` (:83) |

## Invariants
- Every segment endpoint is a junction (tested: `everySegmentEndpointIsAJunction`).
- No intermediate OSM node is a junction unless another way touches it (`junctionsAreSharedNodesAndWayEndsOnly`).
- Segment ids `wayId:index` are unique (`segmentIdsAreUnique`).
- The sum of segment lengths of a way equals the haversine length along its kept nodes (each segment sums consecutive haversine distances).
- Reimport = clear + load, so repeating it gives identical counts (tested in the Testcontainers test and on the real extract: 161 842 junctions, 219 362 segments both times).

## Why this model
- **Junctions only where roads meet**: fewer nodes (about 162 k junctions instead of 413 k road nodes in the Gdańsk box), so Dijkstra and A* touch fewer elements. The geometry is kept on the edge so the route can still be drawn.
- **Edge direction = bike direction**: one-way handling becomes a single boolean instead of two directed edges per street. The routing code (F2) will expand it into directed arcs: forward always, backward only if `!bike_oneway`.
- **Pedestrians ignore one-ways**: simplification; real pedestrian restrictions are rare.

## Rejected alternatives
- Directed edges for both directions in the DB: doubles storage and makes tag changes harder to reason about.
- Importing every OSM node as a graph node: simple but about 2.5× more nodes (413 k vs 162 k) and more memory.
- Upsert (`MERGE`) reimport: it leaves stale data from older extracts; clear-and-load is simpler and correct.
- Single-pass PBF read: unsafe, because parallelpbf does not guarantee that nodes arrive before ways.

## Known limitations
Turn restrictions (`type=restriction`) are ignored. Ways are clipped at the bbox, so routes cannot leave the box. Surface is stored but not used until F2. Only one tag set (see ADR-0002) is interpreted.

## Review questions
<details><summary>1. Why is a node with only one occurrence in the middle of a way not a junction?</summary>

Because nothing else can enter or leave the road there, so no routing decision happens there. Keeping it as a graph node would only add work. Its coordinates still go into the segment geometry for drawing and for the length.
</details>

<details><summary>2. Why does a closed roundabout produce two segments, not one?</summary>

The ring starts and ends at the same node (it appears twice, so it is a junction), and the node where another road joins is a junction too. Cutting at both gives two segments. A single segment from a node back to itself would hide the second entry point.
</details>

<details><summary>3. How is `oneway=-1` handled and why there?</summary>

The edge is flipped at build time (swap endpoints, reverse geometry), so that everywhere downstream `from → to` means the allowed direction. Otherwise every consumer (algorithms, API, benchmark) would need to remember the special case.
</details>

<details><summary>4. A street has `oneway=yes` and `cycleway=opposite_lane`. What do bikes and pedestrians get?</summary>

Bikes: both directions (`bike_oneway=false`), because of the contraflow lane. Pedestrians: both directions, as always.
</details>

<details><summary>5. Why is the PBF read in two passes?</summary>

parallelpbf decodes blocks on several threads and does not guarantee the order of callbacks. A single pass could see a way before the coordinates of its nodes. Pass 1 collects ways and the ids of their nodes, pass 2 collects only those nodes' coordinates, which is order-independent.
</details>

<details><summary>6. What goes wrong at the bbox border, and how do you handle it?</summary>

A way can leave the box. Nodes outside have no coordinates, so we cut the way into runs of known nodes and drop runs with fewer than 2 nodes. The result may contain small dead-end pieces at the border, and routes cannot use roads outside the box.
</details>

<details><summary>7. Why `CREATE` in the writer and not `MERGE`?</summary>

The graph is cleared first, so the data is new; `CREATE` is faster and never silently merges two different things. The uniqueness constraint on `osm_id` would make a duplicate fail loudly.
</details>

<details><summary>8. Name two ways bike routing from this graph will differ from GraphHopper.</summary>

No turn restrictions, and a much simpler access and surface model (for example steps are never bikeable here, and one-way rules for pedestrians are ignored). Differences must be described, not tuned away.
</details>
