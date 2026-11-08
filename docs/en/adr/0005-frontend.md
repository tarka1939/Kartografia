# ADR-0005: Frontend (map, state, errors)

Status: accepted (F4). Builds on ADR-0001 (Angular, Leaflet, own i18n) and ADR-0004 (API contract).

## Decisions
1. **Leaflet 1.9 with OpenStreetMap raster tiles.** Enough for a GeoJSON line, two markers and clicks; far less setup than MapLibre GL.
   The OSM public tile server is acceptable for development and a low-traffic portfolio demo; a public deployment must switch to
   a tile provider whose terms allow it. Attribution is shown by the Leaflet control and in the page footer.
2. **One `RouteSession` service owns the state** (start, end, profile, algorithm, result, error, loading) as signals; the map and the panel
   only read it. Click sequence: first click sets the start, second sets the end and requests the route, a third click starts over.
   Changing profile or algorithm re-requests when both points are set.
3. **Only the latest request counts.** Requests go through `switchMap`, so a slow answer to an older click can never overwrite a newer
   route.
4. **Errors are codes, translated at render time.** The API sends `code`; the panel shows `error.<CODE>` from the dictionary, `error.NETWORK`
   when the server cannot be reached and `error.UNKNOWN` for a code the frontend does not know. Because the translation happens when
   rendering, switching language changes an error already on screen. The English `message` from the API is never shown.
5. **Dev proxy, no CORS.** `ng serve` forwards `/api` to `localhost:8080` (`proxy.conf.json`). How the two parts are served together in
   production is not decided and is out of scope for the project.
6. **Initial view** fits the bounds from `/api/meta`; if the API is down, a fixed view of Gdańsk is used and the error is shown.

## Not verified
Behaviour in real browsers other than the one used in the F4 check; the unit tests run in jsdom, where Leaflet's layout is not real.
