# ADR-0003: Algorithms and cost model

Status: accepted (2026-11-08)

## Decisions
- **Graph in memory (CSR)** with forward and reverse adjacency, one graph per profile. Arcs: forward always (if allowed),
  backward unless the profile forbids it (`bike_oneway`). Rationale: ADR-0002 stores one segment per street; the routing
  graph expands it.
- **Priority queue: `java.util.PriorityQueue` with lazy deletion** (push a new entry on every improvement, skip stale
  entries when popped) instead of a heap with `decrease-key`. Simpler, easy to explain, O(log n) per push; the extra
  entries are bounded by the number of arcs. A custom indexed heap is a possible later optimisation.
- **Cost = travel time in seconds**: `length / (base speed(highway) * surface factor)`. Writing cost as a speed with
  factors <= 1 is the same as a multiplier >= 1 relative to the maximum speed, and makes admissibility structural.
- **Speeds (km/h):** foot 5 (steps 3); bike by road class (cycleway 18 ... primary 12, path 10, footway/pedestrian/bridleway 8),
  times a surface factor (paved 1.0, sett/cobblestone 0.6, gravel 0.65, sand/mud 0.4). Values are assumptions, not measurements;
  they are plain constants in `Profile`.
- **Heuristic** `h(a, b) = haversine(a, b) / maxSpeed(profile)`. Admissible because every arc costs at least
  `length / maxSpeed` and an arc is never shorter than the straight line between its ends. Consistent because haversine obeys
  the triangle inequality. A* therefore settles each node at most once.
- **Bidirectional A***: Pohl-style, each direction uses its own heuristic (to the target, from the source). Stop when
  `min key of either queue >= mu` (best path found). We deliberately do NOT use "the frontiers met". The balanced
  potential variant (Ikeda) is a documented alternative that was not chosen for simplicity.
- **GDS as oracle: only `dijkstra`**. `gds.shortestPath.astar` uses a geographic distance heuristic in metres while our weights
  are seconds, which would make that heuristic inadmissible for the oracle.
- **Packages:** `dev.kartografia.routing.{graph,cost,algo}` (the handoff's `routing/algo`, `routing/cost`).

## Consequences
Per-query allocation is O(n) (distance arrays). Fine for the MVP; the benchmark (F5) will show how much it matters.
Any future cost term that can be below `length / maxSpeed` (for example a downhill bonus) breaks admissibility and must
lower `maxSpeed` consistently.
