# F2 Algorithms: spec

## Goal
Own implementations of Dijkstra, A* and bidirectional A* on an in-memory CSR graph, with `foot` and `bike` time-cost models.

## Design
- `graph/RoutingGraph`: CSR arrays (forward and reverse adjacency), built from `ImportedGraph` per profile.
  A segment becomes a forward arc and, when the profile allows travelling backwards, a reverse arc
  (`bike_oneway` blocks it for bikes; pedestrians always get both).
- `cost/Profile`: speed per highway and surface; arc cost = length / speed (seconds). Maximum speed per profile
  (foot 5 km/h, bike 18 km/h) is the basis of the heuristic.
- `cost/Heuristic`: straight-line haversine distance / maximum speed (admissible and consistent), or zero.
- `algo/`: `Dijkstra`, `AStar`, `BidirectionalAStar` behind `ShortestPathAlgorithm`; result `PathResult` (cost, nodes, arcs,
  settled nodes, nanoseconds).

## Acceptance criteria
1. Tests on small graphs with known answers pass for all three algorithms (line, diamond, one-way, unreachable,
   source = target, and a graph where the first meeting point of the two bidirectional searches is NOT optimal).
2. Property test: for at least 1000 random pairs on a seeded random graph, the cost of A* and bidirectional A* equals the
   cost of Dijkstra, "no path" agrees, and every returned path is a valid chain of arcs whose costs add up.
3. Cost tests: no speed exceeds the profile maximum (so the heuristic is admissible); steps are not bikeable;
   unpaved surfaces are slower.
4. Graph tests: one-way bike segments give one arc, foot gives two; segments not allowed for a profile give none.
5. GDS oracle (Testcontainers with the GDS plugin): our Dijkstra cost equals `gds.shortestPath.dijkstra` for every
   source/target pair on the mini graph, for both profiles.
6. A demonstration test shows that an overestimating heuristic can produce a non-optimal path.
7. `docs/*/explain/algo.md` and `cost.md` exist with review questions. Gate: the author confirms in the agent log.
