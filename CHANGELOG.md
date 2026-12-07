# Changelog

## Version 0.5.54

- Keeps all four phone destinations visible with a standard Material bottom bar and persistent labels.
- Shows the tablet pairing code and phone bridge action on Home for quicker recovery.

## Version 0.5.53

- Replaces the phone's long setup page with Material 3 Expressive Overview, Connect, Ride, and Profile tabs, plus a pinned Next passenger action.
- Handles edge-to-edge system bars and display cutouts on the phone while keeping the tablet launcher immersive.
- Keeps bridge, permission, pairing, reset, profile, music-pick, local-guide, and weather actions connected; reset status now persists when returning to the app.
- Adds Spanish labels for the phone console and uses the shared expressive motion scheme with Ride Companion's existing palette.

## Version 0.5.52

- Brings the phone setup sequence and passenger reset action into easier reach, and routes pairing feedback to the pairing status.
- Makes the phone preview a zoomable tablet-shaped view, prevents stale music results from appearing under a new search, and gives passenger text sizing and screen-reader labels consistent coverage.
- Shortens the single-column Home photo shortcuts and brings saved music picks higher on the page.

## Version 0.5.51

- Adds a read-only passenger tablet preview to the phone setup screen, using the same passenger pages and saved profile details.
- Makes passenger shortcuts, comfort requests, playback artwork, settings, and trivia choices easier to see and use with larger vertically stacked controls.

## Version 0.5.50

- Adds a GitHub Releases update feed, low-frequency background checks, APK verification and an Android installer handoff for both phone and tablet.
- Adds tag-triggered signed APK releases for both existing signing certificates. Android still requires the user to approve each install or update.

## Unreleased

- Created a standalone Ride Companion Android repository from the existing tablet launcher source.
- Kept passenger music, Bluetooth bridge, comfort requests, offline games, profile/settings, and ad-roll runtime assets in the baseline.
- Rebuilt the tablet Home, Music, Comfort, Fun and Info tabs and persistent Android Auto-inspired dock in Material 3 Expressive, routing actions through the existing BLE/music, comfort, game, profile, and display logic.
- Preserved the native ad screensaver and its ad-roll, QR, dimming, and presence behavior.
- Added an Android 17 QPR2 backdrop-blur surface with a high-contrast older-Android fallback, and connected album artwork updates without blocking the UI thread.
- Upgraded the new repository to API 37.2 and added the Compose compiler/runtime dependencies without changing the original source project.
