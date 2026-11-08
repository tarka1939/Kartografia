# Algorithms: Dijkstra, A*, bidirectional A*

Code: `backend/src/main/java/dev/kartografia/routing/algo/` and `graph/RoutingGraph.java`. Decisions: ADR-0003.
Cost model and heuristic: see `cost.md`.

## The graph the algorithms run on
`RoutingGraph` is a CSR graph for one profile. Arcs are sorted by tail, so the out-arcs of node `u` are the ids
`outBegin(u) .. outEnd(u)-1` and a scan is a tight loop over arrays. A second index lists the arcs entering each node
(needed by the backward search). An imported segment becomes one forward arc and, if the profile may go the other way,
one reverse arc (`RoutingGraph.from`, :85; `Profile.allowsBackward`, `Profile.java`:41). Both indexes are built by
counting sort (`RoutingGraph.java`:53 and :74).

## Dijkstra
```
dist[source] = 0; push(source, 0)
while queue not empty:
    u = pop();  if settled[u]: skip;  settled[u] = true
    if u == target: stop
    for each arc u -> v:  if dist[u] + cost < dist[v]:  dist[v] = ..., parent[v] = arc, push(v, dist[v])
```
**Invariant:** when `u` is popped for the first time, `dist[u]` is the true shortest distance.
*Proof sketch.* Suppose a cheaper path to `u` exists. Take its first node `y` that is not settled; its predecessor `x` is
settled, so (by induction) `dist[x]` is exact and the arc `x -> y` was relaxed, giving `dist[y] <= cost of that path prefix <= cost
of the whole cheaper path < dist[u]`, using non-negative arc costs. Then `y` has a queue key below `u`'s key and would have been
popped first. Contradiction. This is why negative costs are rejected in `RoutingGraph.Builder.addArc`.

Lazy deletion: improving `dist[v]` pushes a new entry; the old one stays in the queue and is skipped when popped because
`settled[v]` is already true (`Dijkstra.java`:40).

Complexity: at most one push per arc plus one, each `O(log m)`, so `O((n + m) log m)` time; `O(n + m)` memory for the queue and
`O(n)` for the arrays, allocated per query.

## A*
Same loop, but the queue key is `g(v) + h(v, target)`. With a **consistent** heuristic (`h(u) <= cost(u,v) + h(v)` and
`h(target) = 0`) define reduced costs `c'(u,v) = cost(u,v) + h(v) - h(u) >= 0`. Every source-to-target path changes cost by
the same constant `h(target) - h(source)` under `c'`, so the optimal path is the same, and A* *is* Dijkstra on `c'`. The
Dijkstra invariant therefore holds and a settled node is never reopened (`AStar.java`:49 skip, :58 relax).
Admissible (never above the true cost) follows from consistency plus `h(target) = 0`.

**If `h` overestimates**, a good node can get a key that is too large and the target is popped through a worse route.
`OverestimatingHeuristicTest` has a 4-node example: true best cost 6, A* with a lying `h(2) = 100` returns 11.

## Bidirectional A*
Two A* searches: forward from the source over out-arcs (key `gF(v) + h(v, target)`), backward from the target over in-arcs
(key `gR(v) + h(source, v)`). The shared helper is `mu`, the cost of the best complete path seen so far: when one search scans
an arc whose other end the opposite search has already labelled, the sum is the cost of a real path (`BidirectionalAStar.java`:80
and :98). The meeting arc is stored so the path can be assembled from both trees (`PathBuilder.joinTrees`, :31).

**Stopping rule** (`BidirectionalAStar.java`:69): stop when the smallest key in either queue is `>= mu`.
*Proof sketch.* Suppose a path `P*` with cost `C* < mu` exists. Look only at the forward search, which is an exact A*. Let `v` be
the first node of `P*` not yet settled forward (it exists, otherwise the arc into the target would already have set `mu <= C*`).
Its predecessor is settled with exact `g`, so `v` sits in the queue with `g(v) = dist(v)` and key `dist(v) + h(v) <= dist(v) +
dist(v -> target) = C* < mu` (admissibility). So the smallest forward key is below `mu`, and the rule would not have stopped.
Contradiction. (The same argument works for the backward search, so either condition alone is enough.)

**The wrong rule** is "stop as soon as the two searches touch". The first touching node can lie on a worse path:
`SmallGraphsTest.firstMeetingPointIsNotOptimal` has `0-1-3 = 101` and `0-2-4-3 = 4`. I checked the test has teeth by temporarily
replacing the stop rule with "stop when `mu` is finite": that test and the property test fail.

The search takes a step on the side with the smaller key (`topF <= topR`).

## How correctness is tested
- Hand-made graphs (line, diamond, direction, parallel arcs, zero cost, unreachable, source = target, the trap above) for all
  three algorithms: `SmallGraphsTest`.
- Property test: 1500 seeded random pairs on a 30 x 30 random city with one-ways. A* and bidirectional A* (with haversine and with
  zero heuristic) return the same cost as Dijkstra, agree on "no path", and every path is a valid arc chain whose costs add up:
  `AlgorithmAgreementPropertyTest`. It also checks that A* settles fewer nodes than Dijkstra in total.
- Oracle: our Dijkstra equals `gds.shortestPath.dijkstra` for all 306 ordered junction pairs of the mini network, for both
  profiles: `GdsOracleIntegrationTest`.
- Not yet done: a run on the real Gdańsk graph (needs the Neo4j-to-memory loader, F3) and the benchmark (F5).

## Rejected alternatives
- `decrease-key` heap: more code, no big gain at this size. Revisit if the benchmark shows queue cost dominates.
- Balanced-potential bidirectional A* (Ikeda et al.): the stop rule is then the simple "meeting" test, but it needs a proof about
  reduced costs; Pohl's rule with an explicit `mu` is easier to defend.
- GDS A* as oracle: its heuristic is a geographic distance in metres while our weights are seconds.

## Review questions
<details><summary>1. Why does Dijkstra need non-negative costs?</summary>

The finality argument relies on a path never getting cheaper by extending it. With a negative arc, a node already settled could
later be reached more cheaply through a node popped afterwards, so a settled `dist` would not be final.
</details>

<details><summary>2. What is "lazy deletion" and what does it cost?</summary>

Instead of lowering a key inside the heap, we push another entry and skip the outdated one when popped (`settled[u]`). The queue
can hold up to one entry per relaxation, so up to `m + 1`, but each operation stays `O(log m)`.
</details>

<details><summary>3. What happens if the heuristic overestimates?</summary>

A* may pop the target through a worse route because the better route's nodes got inflated keys. The result is a valid but non-optimal
path. See `OverestimatingHeuristicTest` (6 vs 11).
</details>

<details><summary>4. Why is the haversine / max-speed heuristic consistent and not only admissible?</summary>

Haversine distance satisfies the triangle inequality, so `d(u,t) <= d(u,v) + d(v,t)`. An arc costs at least `d(u,v)/maxSpeed`
(its length is at least the straight line, and speed at most `maxSpeed`). Hence `h(u) <= cost(u,v) + h(v)`.
</details>

<details><summary>5. Why can plain A* skip reopening settled nodes?</summary>

With a consistent heuristic the reduced costs are non-negative, and A* is Dijkstra on them, so settled nodes are final. With a
merely admissible heuristic that would not be guaranteed.
</details>

<details><summary>6. Why is "stop when the searches meet" wrong for bidirectional search, and what is the correct rule?</summary>

The first meeting gives only a path, not the best one; the frontier on the other side may still be about to complete a cheaper
path. Correct: keep the best `mu` and stop only when the smallest queue key of a search reaches `mu`.
</details>

<details><summary>7. How is the final path assembled in the bidirectional case?</summary>

`mu` is attached to a specific arc (`meetArc`). The forward tree gives source to its tail, the backward tree gives its head to the
target. The result cost is the sum of the arcs actually returned, so a bug cannot hide behind the stored `mu`.
</details>

<details><summary>8. A* visits fewer nodes than Dijkstra. Is it always faster in wall-clock time?</summary>

Not necessarily. Each relaxation also computes a haversine (trig functions), and the per-query array allocation is the same. The
benchmark in F5 measures both settled nodes and time.
</details>

<details><summary>9. Why does the Neo4j-based search lose to the in-memory one, and why do we still use Neo4j?</summary>

Pointer-chasing and a round trip per expansion cost far more than array scans. Neo4j is the system of record for the graph, for
spatial lookup (nearest junction) and for the GDS oracle; the in-memory CSR is the fast copy.
</details>
