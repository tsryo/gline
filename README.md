# WaySwap

An Android app that moves a route from one app to another. A route comes in as
a Google Maps directions link or as a GPX, TCX, KML or KMZ file, and goes out
as one clean GPX to the app you pick, such as Beeline, Komoot or OsmAnd.

## How it works

- **From Google Maps:** plan a route, use **Share directions** and pick
  WaySwap (or paste the link into the app). WaySwap expands the link, works
  out the stops and travel mode, finds place names with the phone's own
  geocoder or
  [Nominatim](https://nominatim.openstreetmap.org/), and plans the roads
  between the stops with the [OSRM](https://project-osrm.org/) server that
  FOSSGIS runs on OpenStreetMap data.
- **From a route file:** open or share a GPX, TCX, KML or KMZ file with
  WaySwap, or tap **Open a route file**. WaySwap joins its lines into one
  track and keeps its named points as waypoints.
- **Out:** the GPX has the stops as waypoints and the line as one track. Lines
  are thinned to keep the file under 4 MB, Beeline's limit. Open it in the app
  you pick (WaySwap remembers it), share it, or save it to `Downloads/WaySwap`.

Nothing is stored off the phone. The only network calls are the Maps link (to
Google, to expand it), place names (to the phone's geocoder or Nominatim, once
each: found places are kept on the phone) and stop coordinates (to the
routing server), and only for Maps links.

## Building

Standard Gradle/Android Studio project.

```
./gradlew assembleDebug
```

Requires a local Android SDK (set `sdk.dir` in `local.properties`, which
Android Studio generates automatically and is not checked into the repo).

## License

MIT — see [LICENSE](LICENSE).
