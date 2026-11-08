# F4 Frontend: specification

Goal: a bilingual (PL/EN) map page where the user clicks a start and an end, picks profile and algorithm, and sees the route and its
statistics. Decisions: ADR-0005.

## Acceptance criteria
1. A map with OSM tiles and attribution; initial view fitted to `/api/meta` bounds.
2. Click sequence start, end (route requested), third click starts over; a Clear button resets.
3. The route is drawn from the GeoJSON `[lon, lat]` coordinates (swapped correctly for Leaflet), with start and end markers at the snapped points.
4. Profile (foot/bike) and algorithm selectors; changing either re-requests when both points are set.
5. Statistics panel: distance (m below 1 km, else km), time (min), nodes settled, search time (ms), snap distances.
6. Every API error code has a PL and an EN message; network failure and unknown codes are handled; switching language updates a message already shown.
7. A slow response to an older request never overwrites a newer one.
8. All UI text exists in both languages (key parity test); `npm run build` and `npm test` pass.
9. Manual check against the real backend with a browser: click, route drawn, language switch, error case. Recorded in the agent log.

## Definition of done
`npm --prefix frontend run build` and `npm --prefix frontend test -- --watch=false` green; items 2 to 7 covered by named tests; item 9 recorded.
