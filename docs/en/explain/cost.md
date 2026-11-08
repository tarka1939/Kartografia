# Cost model and heuristic

Code: `backend/src/main/java/dev/kartografia/routing/cost/` (`Profile.java`, `Heuristic.java`). Decisions: ADR-0003.

## Cost of an arc
`cost = length_m / speed`, in seconds. `speed = base speed(profile, highway) * surface factor`
(`Profile.speedMps`, `Profile.java`:51). Surface factors are in (0, 1]: rough surfaces slow you down, nothing speeds you up.

| Profile | Base speeds (km/h) | Maximum |
|---|---|---|
| foot | 5 everywhere, steps 3 | 5 |
| bike | cycleway 18; residential, tertiary, unclassified 16; living_street, service, secondary 14; primary, track 12; path 10; footway, pedestrian, bridleway, corridor 8; unknown 12 | 18 |

Bike surface factors: paved 1.0, paving_stones 0.9, compacted/fine_gravel 0.8, gravel 0.65, sett/cobblestone/unpaved/dirt/grass
0.6, sand/mud 0.4. Foot: sand 0.6, mud 0.5, gravel/unpaved/grass 0.85, sett 0.95. All numbers are assumptions I chose, not
measurements. They live in one place and are meant to be argued about, not trusted.

Direction: pedestrians get both directions on every segment; bikes get only the allowed direction on one-way segments
(`Profile.allowsBackward`, :41).

## Heuristic
`h(a, b) = haversine(a, b) / maxSpeed(profile)` (`Heuristic.haversine`, `Heuristic.java`:26).

**Admissible.** Any real path from `a` to `b` is at least as long as the straight line, and every arc is traversed at most at
`maxSpeed`, so its time is at least `haversine / maxSpeed`.

**Consistent.** For an arc `u -> v`: `cost(u,v) >= length(u,v)/maxSpeed >= haversine(u,v)/maxSpeed`, and the triangle inequality
gives `haversine(u,t) <= haversine(u,v) + haversine(v,t)`. Dividing by `maxSpeed`: `h(u) <= cost(u,v) + h(v)`.

**The rule that keeps it true:** no speed may exceed `maxSpeed` (`ProfileTest.noSpeedExceedsTheProfileMaximum`, all highway and
surface values), and arc length must be at least the straight line, which holds because lengths are sums of haversine distances
along the geometry. Writing cost as "speed with factors <= 1" is the same as "multiplier >= 1" from the handoff.

**What would break it:** a downhill bonus, a faster class than `maxSpeed`, or costs below `length / maxSpeed`. Any such change
must also raise `maxSpeed`, which weakens the heuristic.

## Default objective
Travel time (decision at kickoff). Pure distance would be `speed = 1 m/s` for every arc and `maxSpeed = 1`; the same code works.

## Review questions
<details><summary>1. Why divide by the maximum speed and not by the average?</summary>

A lower bound must hold for the fastest possible case. With the average, an arc travelled faster than average could cost less than
`h` promises, so `h` would overestimate and A* could return a non-optimal path.
</details>

<details><summary>2. Surface factors are 1.0 or less. What if I add a bonus for a smooth bike path of 1.1?</summary>

Then speed can exceed the base speed, so the arc can cost less than `length / maxSpeed` for that base speed. Unless `maxSpeed` is
raised to cover it, the heuristic overestimates and A* loses optimality. `ProfileTest` would fail.
</details>

<details><summary>3. Why is a straight line a lower bound on the cost of a real route?</summary>

On a sphere the great-circle distance is the shortest distance between two points. The road geometry is a polyline between points,
so it is at least that long. The arc length uses haversine along the polyline.
</details>

<details><summary>4. How could the cost model make bike and foot routes differ for the same two points?</summary>

Different arc sets (steps and footways are not bikeable, one-ways bind only bikes) and different speeds per road class. A bike
may prefer a longer cycleway over a shorter primary road.
</details>

<details><summary>5. Where do GraphHopper's results differ from ours, and should we tune our model to match?</summary>

GraphHopper uses richer rules (turn restrictions, road class preferences, more tags). Differences are expected. We describe them and
do not tune our model to agree, because agreement would hide what each model actually does.
</details>

<details><summary>6. Why is the heuristic required to be symmetric in the bidirectional search?</summary>

The backward search needs a lower bound on the cost from the source to a node `v` and reuses the same function with swapped
arguments. A symmetric function (great-circle distance divided by one constant) makes `h(source, v)` valid for that purpose.
</details>
