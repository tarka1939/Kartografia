# F5 Benchmark: zadania

- [x] ADR-0006, specyfikacja, zadania
- [x] Najpierw testy: losowanie par, statystyki, runner (zgodność, protokół), silnik GDS (Testcontainers), raporty i podmiana w README
- [x] `PairSampler`, `Statistics`, `Engine` + silniki własne, `BenchmarkRunner`, `GdsEngine`
- [x] `ReportWriter` (markdown, SVG, JSON), `ReadmeInjector`, zapis środowiska
- [x] Runner Springa (`--bench.run=true`) i `bench/run.sh`
- [x] Wszystkie testy backendu zielone (135)
- [x] Prawdziwy przebieg na Gdańsku, oba profile; liczby i zastrzeżenia w dzienniku agenta
- [x] Tabele i wykres w README (EN + PL), wpis w dzienniku agenta
- [ ] Etap B: GraphHopper (wymaga zgody autora na zależność)
- [ ] Dlaczego A* dwukierunkowy jest tu wolniejszy od A* i dlaczego stosunek czasów A* jest mniejszy niż stosunek węzłów: niezbadane
- [ ] Przyczyna zmienności między przebiegami (do 54%): nie znaleziona
