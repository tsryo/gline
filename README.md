# WaySwap

An Android app that turns a shared Google Maps directions link into a GPX
route file, ready to import into [Beeline](https://beeline.co) or any other
app that accepts GPX routes.

## How it works

1. In Google Maps, plan a route and use **Share directions**, sending it to
   WaySwap (or paste the shared text/link directly into the app).
2. WaySwap expands the link, works out the stops and travel mode, and geocodes
   any place names.
3. The road route between stops comes from the free
   [OSRM](https://project-osrm.org/) server that FOSSGIS runs on OpenStreetMap data.
4. The resulting route is written out as a `.gpx` file and handed straight to
   an installed GPX-capable app (e.g. Beeline), or shared/saved otherwise.

Geocoding of place names uses [Nominatim](https://nominatim.openstreetmap.org/).

## Building

Standard Gradle/Android Studio project.

```
./gradlew assembleDebug
```

Requires a local Android SDK (set `sdk.dir` in `local.properties`, which
Android Studio generates automatically and is not checked into the repo).

## License

MIT — see [LICENSE](LICENSE).
