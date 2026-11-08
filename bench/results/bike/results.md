#### Profile: bike

Search time per query in ms, median / 95th percentile over pairs.

| Engine | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 3.42 / 7.59 | 13.30 / 25.11 | 28.52 / 36.75 |
| astar | 1.33 / 3.15 | 5.68 / 14.15 | 15.90 / 34.28 |
| bidirectional-astar | 2.62 / 7.53 | 15.05 / 32.69 | 38.28 / 72.69 |
| gds-dijkstra | 9.11 / 14.56 | 21.00 / 35.25 | 39.70 / 53.24 |
| graphhopper-flex | 7.47 / 20.47 | 35.86 / 85.75 | 90.09 / 190.15 |
| graphhopper-ch | 1.64 / 2.30 | 2.33 / 3.23 | 2.89 / 3.95 |
| api-astar | 1.63 / 3.71 | 5.94 / 13.84 | 15.54 / 32.87 |
| gds-roundtrip | 3.24 / 3.76 | 3.13 / 3.56 | 3.18 / 3.54 |
| snap | 0.13 / 0.14 | 0.13 / 0.15 | 0.13 / 0.14 |

Nodes settled per query (median over pairs); a dash means the engine does not report it.

| Engine | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 8752 | 33651 | 67852 |
| astar | 2218 | 10433 | 27357 |
| bidirectional-astar | 3969 | 22839 | 59277 |
| gds-dijkstra | – | – | – |
| graphhopper-flex | – | – | – |
| graphhopper-ch | – | – | – |
| api-astar | 2218 | 10433 | 27357 |
| gds-roundtrip | – | – | – |
| snap | – | – | – |
