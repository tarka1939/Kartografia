#### Profile: foot

Search time per query in ms, median / 95th percentile over pairs.

| Engine | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 4.78 / 9.85 | 20.80 / 39.01 | 37.69 / 47.00 |
| astar | 1.15 / 2.52 | 4.75 / 11.04 | 13.70 / 29.60 |
| bidirectional-astar | 2.57 / 5.33 | 11.73 / 27.29 | 32.45 / 67.89 |
| gds-dijkstra | 11.62 / 19.19 | 35.26 / 67.96 | 60.26 / 79.62 |
| graphhopper-flex | 7.14 / 14.67 | 31.80 / 68.48 | 70.26 / 126.61 |
| graphhopper-ch | 1.31 / 1.78 | 1.89 / 2.44 | 2.26 / 3.14 |
| api-astar | 1.47 / 2.77 | 5.19 / 11.42 | 14.12 / 29.97 |
| gds-roundtrip | 3.10 / 3.47 | 3.08 / 3.38 | 3.01 / 3.55 |
| snap | 0.15 / 0.20 | 0.15 / 0.22 | 0.15 / 0.19 |

Nodes settled per query (median over pairs); a dash means the engine does not report it.

| Engine | short 1-3 km | medium 3-8 km | long 8-15 km |
|---|---|---|---|
| dijkstra | 16618 | 67690 | 120027 |
| astar | 2152 | 10767 | 30185 |
| bidirectional-astar | 4493 | 22203 | 56806 |
| gds-dijkstra | – | – | – |
| graphhopper-flex | – | – | – |
| graphhopper-ch | – | – | – |
| api-astar | 2152 | 10767 | 30185 |
| gds-roundtrip | – | – | – |
| snap | – | – | – |
