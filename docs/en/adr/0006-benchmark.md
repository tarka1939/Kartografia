# ADR-0006: Benchmark design

Status: accepted (F5). Builds on ADR-0003 (algorithms, cost) and ADR-0004 (graph in memory).

## Decisions
1. **A purpose-built harness inside the backend module, not JMH.** It is started with `--bench.run=true` (no web server), loads the same
   graph from Neo4j that the API serves, and measures whole queries of 1 to 100 ms. JMH is built for micro-benchmarks and would add a
   second build setup, forks and annotation processing; what this project needs is a distribution of per-pair times over a fixed set of
   pairs, which a small harness gives directly. The price: we must get warm-up and noise handling right ourselves, so the protocol below
   is written down and the harness has tests.
2. **Pairs.** Seeded (`Random(seed)`, default 42), drawn from the largest strongly connected component of each profile (so every pair has a
   route), and stratified by straight-line distance into three buckets (short 1 to 3 km, medium 3 to 8 km, long 8 to 15 km), the same number
   per bucket (default 100). All engines receive exactly the same pairs. A bucket that cannot be filled is an error, not a silent shortfall.
3. **Protocol.** `W` warm-up passes over all pairs (default 3, not recorded), then `R` measured passes (default 5). Inside a pass the order is
   engine by engine over all pairs, and the engine order is rotated from pass to pass, so no engine always runs first or right after the
   same neighbour. The time of a pair is the median of its `R` measurements; a cell of the report is the median, the 95th percentile
   (nearest rank) and the mean over the pairs of a bucket. Hardware, OS, JVM and heap are recorded with the results.
4. **What is timed.** Own algorithms: the search only (`PathResult.nanos`, no snapping, no geometry). GDS: the wall time of one Cypher call
   over Bolt, which includes the round trip, the two node look-ups and streaming the path back. That overhead is measured separately
   (the same call shape on the source node with no search) and printed next to the GDS rows; it is never subtracted. Two extra rows
   close the gaps left open in F3: snapping alone, and `RouteService` end to end in process (snap, A*, geometry).
5. **Agreement is a precondition.** In every pass, for every pair, all engines must return the same cost (relative tolerance 1e-6), or the
   run aborts with the pair and the engines. A speed number of a wrong algorithm is not reported.
6. **GDS comparator: Dijkstra only, on our arcs.** The arcs and costs of our graph are projected into GDS (Cypher aggregation, no writes to
   the database), so both sides search an identical weighted graph. GDS A* is left out: as far as I know it takes a haversine heuristic
   over latitude and longitude properties and cannot scale it to seconds, so with a time cost it would not be admissible. Not checked in
   the GDS documentation; the harness would have to be extended if that turns out to be wrong.
7. **GraphHopper 11.1 (stage B; the author agreed to the dependency and to building its graph from the local PBF).** In process, built-in `foot`
   and `bike` models, two engines on one instance: `graphhopper-flex` (contraction hierarchies disabled, a search on the unpreprocessed
   graph, the nearest thing to ours) and `graphhopper-ch` (contraction hierarchies, which need preprocessing; their import time is
   reported). GraphHopper has its own cost model, its own snapping and its own graph, so equality is not expected: it is not part of
   the agreement check, and a separate table gives, per bucket, the median and 5th to 95th percentile of GraphHopper's distance and time
   divided by ours, plus the pairs it found no route for. The differences are described, not adjusted away. Two known sources: the
   GraphHopper graph is built from the whole Pomorskie extract, not clipped to our bounding box (clipping needs a tool I do not have), so
   a route may leave the box; and its speeds and priorities differ from ours. Its charged time is the wall time of `hopper.route` (snapping,
   search and response building), so the like-for-like row from our side is `api-astar`, not the search-only rows. The heap of the
   benchmark JVM is raised to 4 GB for this reason.
8. **Output** in `bench/results/<profile>/`: `results.json` (all numbers), `results.md` (table), `chart.svg` (median time per engine and
   bucket on a log axis). The README tables are rewritten between `<!-- bench:start -->` and `<!-- bench:end -->` markers in both
   languages by the same command (`bash bench/run.sh`).

## Not verified / limits
- Two full runs on the same machine differed by up to 54% in absolute time (the settled-node counts were identical), cause unknown. Trust
  the ordering of the engines and the node counts, not the exact milliseconds.
- One machine, one run configuration; no claim about other hardware.
- Noise sources not controlled: other processes, CPU frequency scaling, GC pauses (the heap is set explicitly but GC is the default).
- GDS Community edition and one `neo4j` container: concurrency is not tested; all queries are sequential.
