#### Profile: foot

Search time per query in ms, median / 95th percentile over pairs.

| Engine | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 7.38 / 15.52 | 33.57 / 64.18 | 60.11 / 75.00 |
| astar | 1.75 / 3.71 | 7.55 / 17.79 | 22.86 / 48.18 |
| bidirectional-astar | 3.46 / 7.96 | 16.31 / 40.67 | 46.99 / 103.14 |
| gds-dijkstra | 12.98 / 21.34 | 42.58 / 79.26 | 71.98 / 92.36 |
| api-astar | 2.21 / 4.21 | 7.87 / 17.56 | 21.97 / 45.01 |
| gds-roundtrip | 3.84 / 4.16 | 3.86 / 4.26 | 3.81 / 4.33 |
| snap | 0.24 / 0.32 | 0.25 / 0.33 | 0.25 / 0.30 |

Nodes settled per query (median over pairs); a dash means the engine does not report it.

| Engine | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 16618 | 67690 | 120027 |
| astar | 2152 | 10767 | 30185 |
| bidirectional-astar | 4493 | 22203 | 56806 |
| gds-dijkstra | – | – | – |
| api-astar | 2152 | 10767 | 30185 |
| gds-roundtrip | – | – | – |
| snap | – | – | – |
