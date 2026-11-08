# F5 Benchmark: tasks

- [x] ADR-0006, spec, tasks
- [x] Failing tests first: pair sampler, statistics, runner (agreement, protocol), GDS engine (Testcontainers), reports and README injection
- [x] `PairSampler`, `Statistics`, `Engine` + own engines, `BenchmarkRunner`, `GdsEngine`
- [x] `ReportWriter` (markdown, SVG, JSON), `ReadmeInjector`, environment capture
- [x] Spring runner (`--bench.run=true`) and `bench/run.sh`
- [x] All backend tests green (135)
- [x] Real run on Gdańsk, both profiles; numbers and caveats in the agent log
- [x] README tables and chart (EN + PL), agent-log entry
- [ ] Stage B: GraphHopper (needs the author's permission for the dependency)
- [ ] Why bidirectional A* is slower than A* here, and why the A* time ratio is smaller than its node ratio: not investigated
- [ ] Cause of the run-to-run variation (up to 54%): not found
