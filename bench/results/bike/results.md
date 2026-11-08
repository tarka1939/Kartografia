#### Profile: bike

Search time per query in ms, median / 95th percentile over pairs.

| Engine | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 3.66 / 8.10 | 15.91 / 28.31 | 31.75 / 43.56 |
| astar | 1.32 / 3.14 | 5.79 / 14.27 | 16.29 / 37.44 |
| bidirectional-astar | 3.30 / 8.79 | 15.86 / 36.11 | 41.86 / 83.31 |
| gds-dijkstra | 8.82 / 13.61 | 22.00 / 37.24 | 41.06 / 55.14 |
| api-astar | 1.86 / 3.98 | 6.90 / 15.83 | 16.84 / 37.06 |
| gds-roundtrip | 3.75 / 4.42 | 3.64 / 4.16 | 3.74 / 4.20 |
| snap | 0.16 / 0.22 | 0.16 / 0.21 | 0.16 / 0.21 |

Nodes settled per query (median over pairs); a dash means the engine does not report it.

| Engine | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 8752 | 33651 | 67852 |
| astar | 2218 | 10433 | 27357 |
| bidirectional-astar | 3969 | 22839 | 59277 |
| gds-dijkstra | – | – | – |
| api-astar | 2218 | 10433 | 27357 |
| gds-roundtrip | – | – | – |
| snap | – | – | – |
