# Route from a map picture: idea for the route hub

Noted 2026-11-29 from a try-brain message (agent mail
`20261129-125800-try-brain-route-from-map-picture`). Not decided: Tseko picks scope.
The Play Store listing itself was set aside on 2026-11-21 ("That can be in the future").

## The idea

One more way into the route hub described in
`research/2026-11-21 route sharing between apps.md`: a screenshot of a route map (an event
or festival map, a walking tour) becomes a walkable GPX. Navigation stays with the apps that
already follow a GPX (Komoot, OsmAnd, Organic Maps, Beeline). The hard step, picture to a
correct track, has no app that the try-brain session knew of. That was not searched, so
whether one exists is unknown.

## Where it came from

On 2026-11-29 Tseko wanted a GPX of the Amsterdam Light Festival walking loop. Free ChatGPT
had made one from a route-map picture, and it was badly off. A try-brain session rebuilt it
from a better screenshot. Measured against the 68 route-line dashes on that screenshot:

| Track | Median | 90% | Max | Over 40 m |
|---|---|---|---|---|
| ChatGPT GPX | 39 m | 84 m | 147 m | 33 of 68 |
| Rebuilt GPX | 8 m | 16 m | 29 m | 0 of 68 |

The prototype (Python scripts, inputs, outputs, a README) is in try-brain, not here:
`C:\Development\github\try-brain\drafts\2026-11-29 Route from a map picture\`.

## How the prototype works

1. Fetch walkable ways and water from Overpass, and OpenStreetMap tiles at zoom 17.
2. Line the screenshot up with the map: FFT cross-correlation of water masks over scale,
   assuming north-up Web Mercator (no rotation). Water overlap scored 0.72.
3. Pick the route line out by colour, and the artwork icons as circles.
4. Waypoints by hand. This was the slow part (which canal bank, where the map draws the line
   down the middle of a canal).
5. Dijkstra over walkable ways, then loop clean-up, a point every 12 m, and pins ordered
   along the loop.

## What an app would need

- **Route maps are drawings, not tracks.** Lines run down canals, through blocks, or stop
  short. Snap to walkable ways.
- **Replace the hand-picked waypoints.** Map matching the extracted points (OSRM `match`,
  foot profile) might do it. Not tried.
- **Line-up without water.** It worked from canals alone; a city without water would need
  street shapes.
- **Output per app.** Beeline wants one track per file (Breadcrumb mode skips map
  matching). Komoot keeps the line with "Stick to original route" but drops GPX waypoints.
  Garmin takes it as a Course through Garmin Connect. Same as the 2026-11-21 note on
  multi-track files.
- **Services.** Overpass was unreliable on the day (main server 502, two mirrors timed out,
  `maps.mail.ru` answered). The OSM tile and Nominatim policies forbid heavy use, so an app
  needs fallbacks or map data on the device.

## Suggested first shape (try-brain's suggestion, not decided)

Semi-automatic: the user taps two or three spots that match between the picture and the
map, then taps the route line's colour, and gets a single-track GPX (pins in a second file
or as waypoints). Before it goes into the app, try it on a few more event maps as a PC
script.

Done, by try-brain's to-do: a screenshot of an event route map becomes a walkable GPX on
the phone with no hand-picked waypoints.

Street data in the prototype: (c) OpenStreetMap contributors, ODbL.
