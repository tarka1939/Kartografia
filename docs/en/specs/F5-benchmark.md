# F5 Benchmark: specification

Goal: a repeatable measurement of Dijkstra, A*, bidirectional A*, GDS Dijkstra (and, in stage B, GraphHopper) on the real Gdańsk graph,
with the method written down. Decisions: ADR-0006.

## Acceptance criteria
1. Pair sampling is deterministic for a seed, draws only from the largest strongly connected component, fills every distance bucket with
   the requested number of pairs, and fails loudly when a bucket cannot be filled.
2. Median and 95th percentile (nearest rank) are correct on hand-counted samples, including even sizes and a single value.
3. The runner aborts with a message naming the pair and the engines when two engines disagree on the cost; the own three algorithms agree
   on every sampled pair of the mini network.
4. The protocol (warm-up passes, measured passes, rotated engine order, median per pair) is covered by a test with a fake engine that
   records the call sequence.
5. The GDS engine returns the same cost as our Dijkstra on the mini network (Testcontainers), and drops its projection afterwards.
6. Reports: the markdown table, the SVG chart (well-formed XML, bars ordered by value) and the JSON are generated from a result object;
   the README block between the markers is replaced in place and nothing outside it changes.
7. `bash bench/run.sh` runs everything on the Gdańsk graph for both profiles and writes `bench/results/<profile>/`.
8. The real run is recorded in the agent log with the numbers, the hardware and what was not controlled; snapping alone and the
   warmed-up end-to-end request time (open since F3) are reported.
9. Stage B: GraphHopper 11.1 as two engines (flexible and contraction hierarchies) in the timing tables, and a comparison table of its distance and time against ours per bucket (median, 5th to 95th percentile, pairs without a route); the pure comparison statistics are covered by hand-counted tests and the engine by an integration test on the mini network.

## Definition of done
`mvn -f backend verify` green with the new tests; `bash bench/run.sh` completes with all engines in agreement; tables and chart in both
READMEs come from that run; items 1 to 6 covered by named tests; item 8 recorded.
