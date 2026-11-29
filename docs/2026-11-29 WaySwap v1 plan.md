# WaySwap v1 plan

Written 2026-11-29. GLine becomes **WaySwap**, a route hub on the phone: a route comes in
from one app and goes out as a clean GPX to another. Built on the research in
`research/2026-11-21 route sharing between apps.md`.

## Decisions

| What | Decision | Who, when |
|---|---|---|
| Name | WaySwap. A web search found no app by that name; WeSwap is a travel money app. Not a trademark search. | Tseko, typed on the phone, 2026-11-29 14:37 |
| Scope | "Hub only": route files and Maps links in, one clean GPX out. No map-picture input in v1. | Tseko, tap on the phone, 2026-11-29 15:36 |
| Play Store | Later ("That can be in the future"). v1 is for his own phone. | Tseko, 2026-11-21 |
| Google routing with a user key | Removed. Routes API terms 19.2 bar its routes on a non-Google map, and every GPX we make ends up on one. | Claude, cheap to undo (git history) |
| Package name | `io.github.tsryo.wayswap`. It installs as a new app beside GLine; GLine's saved settings don't carry over. | Claude, from the 2026-11-21 proposal |

## What v1 does

**In**
- A Google Maps "Share directions" link, shared or pasted, as GLine does today.
- A GPX, TCX, KML or KMZ file, opened ("Open with") or shared from any app: Files,
  WhatsApp, a GPX from the Strava website, a Komoot or Beeline export. Plus an "Open file"
  button in the app.

**On the way**
- Read tracks, routes (`<rte>`) and waypoints from the file.
- Merge several tracks or segments into one track, in file order, with a note when a gap
  between them is wider than 1 km.
- Drop repeated points, then thin the line (Douglas-Peucker) until the file is under
  4 MB, Beeline's limit. Stops are never thinned away. The note says how many points
  were dropped.
- Warn above 1,500 km, Beeline's turn-by-turn limit (today's code warns at 240 km, an
  older limit).

**Out**
- One GPX 1.1 file in today's shape: stops as `<wpt>`, one `<trk>`, no `<rte>` and no
  extensions (`GpxWriter.kt`).
- "Open in…": the installed apps that open GPX files, with the last one picked remembered.
  This replaces "Open in Beeline".
- Share, and Save to `Downloads/WaySwap`.

**Good behaviour towards the free OSM services** (research note, OpenStreetMap section)
- Show "© OpenStreetMap contributors" with the result, and name the routing server.
- A User-Agent that names WaySwap and gives a contact URL.
- Cache geocoded place names on the phone, so a repeated stop doesn't ask Nominatim again.

**Not in v1:** FIT files, the map-picture input (`research/2026-11-29 route from a map
picture.md`), the Strava, Komoot and Garmin APIs, a map with tiles, the Play Store listing
and its signing key.

## Steps

Each step is small, has its tests written first (where code can carry them) and ends with
`./gradlew testDebugUnitTest assembleDebug` passing. Commit and push after each.

1. **Rename.** `applicationId` and `namespace` to `io.github.tsryo.wayswap`, the Kotlin
   package moved with it, app name and share label (`strings.xml`), the screen's title and
   tagline (`MainActivity.kt`), `Http.USER_AGENT`, the `GpxWriter` creator and the
   Downloads folder. No behaviour change.
2. **Remove Google routing.** `GoogleRouter`, `RoutingEngine`, the key field and settings
   card, and the engine chips. OSRM stays the only router.
3. **Read route files.** A `RouteFileReader` that turns GPX, TCX, KML and KMZ into one
   shape: a name, a list of tracks, and the waypoints. Tests with small fixture files in
   `app/src/test/resources/`: a single track, multi-track, a `<rte>`-only GPX, a TCX
   course, a KML `LineString`, a KMZ, and a file that isn't a route (a clear error).
4. **Clean up.** Merging, de-duplicating and thinning to a byte budget, as pure functions
   with tests: thinning keeps the first and last points and all stops, and the written file
   comes in under the budget.
5. **Take files in.** Intent filters for `VIEW` and `SEND` of files (GPX, TCX, KML, KMZ
   types, plus `application/octet-stream`, which many apps send, sniffed by content), and an
   "Open file" button. The view model gets a file path beside the link path; both end in the
   same result card.
6. **Hand files out.** "Open in…" with the app list and the remembered pick, Share, Save.
   The 1,500 km note.
7. **OSM manners.** Attribution in the result card, the User-Agent with a contact URL, and
   an on-device geocode cache with a test.
8. **Check on the phone.** Install over USB or Wi-Fi (the `phone-usb` skill first), then:
   a Komoot or Strava GPX → WaySwap → Beeline; a Beeline export → WaySwap → another app;
   a Google Maps link → WaySwap → Beeline, as before.

## Done when

One route goes from one app to another through WaySwap on Tseko's phone (step 8), and the
Maps link still works. That is the to-do's own test; its second half, a drafted store
listing, waits with the Play Store.

## Open, for later

- Rename the GitHub repo `tsryo/gline` to match. It changes public URLs, so it's Tseko's
  call.
- After v1: the map-picture input as a PC script on more event maps first, then FIT, then
  the store listing.
