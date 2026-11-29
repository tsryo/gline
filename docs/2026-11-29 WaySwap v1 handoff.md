# WaySwap v1: handoff

Written 2026-11-29 ~15:45, updated ~19:00, for a fresh session to pick up from. Tseko asked every
session to save its state before he shut things down.

## Where it stands

- **Decided** (by Tseko, on the phone, 2026-11-29): the name WaySwap, and the "Hub only"
  scope. Details and reasons: `docs/2026-11-29 WaySwap v1 plan.md`.
- **Written and pushed:** that plan, on branch `wayswap-v1` (commit `9b7286d`), which
  also carries the research (`research/`). Not merged into `main`.
- **Built, 2026-11-29 18:20 to 19:00:** steps 1 to 7 of the plan, each committed and
  pushed on `wayswap-v1`: rename `14c299c`, Google routing removed `931825e`, file reader
  `edc93d0`, line cleaner `16969a3`, files in and out `5d8a773`, geocode cache and OSM
  credit `c278f7b`. 44 unit tests pass and the debug APK builds.
- **Not yet checked on the phone.** Nothing has been installed. The Android parts (intent
  filters, "Open in…" app list, the Open a route file button) have no unit tests, so step 8
  is where they're first seen working.

## To pick up

1. `git switch wayswap-v1` in `C:\Development\gline`.
2. Step 8 of `docs/2026-11-29 WaySwap v1 plan.md`: needs Tseko and the phone over adb, so
   use the `phone-usb` skill first. Install `app/build/outputs/apk/debug/app-debug.apk`
   (package `io.github.tsryo.wayswap`; it installs beside GLine), then: a Komoot or Strava
   GPX → WaySwap → Beeline; a Beeline export → WaySwap → another app; a Google Maps link →
   WaySwap → Beeline.

## Still for Tseko to pick

- Nothing until the phone test.
- Later: whether to rename the GitHub repo `tsryo/gline` (it changes public URLs), whether
  to uninstall the old GLine app, and whether to merge `wayswap-v1` into `main`.
