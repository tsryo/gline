# WaySwap v1: handoff

Written 2026-11-29 ~15:45, for a fresh session to pick up from. Tseko asked every
session to save its state before he shut things down.

## Where it stands

- **Decided** (by Tseko, on the phone, 2026-11-29): the name WaySwap, and the "Hub only"
  scope. Details and reasons: `docs/2026-11-29 WaySwap v1 plan.md`.
- **Written and pushed:** that plan, on branch `wayswap-v1` (commit `9b7286d`), which
  also carries the research (`research/`). Not merged into `main`.
- **Not started:** the build. No app code has changed. Tseko's tap at 15:38 said to start
  "All after 17:10", when the 5-hour usage window reset. A timer for 17:13 was set in the
  session that wrote this, but it lived only in that session, so don't count on it.

## To pick up

1. `git switch wayswap-v1` in `C:\Development\gline`.
2. Read `docs/2026-11-29 WaySwap v1 plan.md` and start at step 1 (rename). Tests first,
   `./gradlew testDebugUnitTest assembleDebug` after each step, commit and push each step.
3. Step 8 (check on the phone) needs Tseko and the phone over adb: use the `phone-usb`
   skill first.

## Still for Tseko to pick

- Nothing for steps 1 to 7.
- Later: whether to rename the GitHub repo `tsryo/gline` (it changes public URLs).
