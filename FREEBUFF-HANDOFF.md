# FREEBUFF handoff — Ride Companion 0.5.80

## Repository and working state

- Repository: `saappleg/Ride-Companion`
- Workspace: `/workspace/scratch/51b288bfe2d2/ride-companion`
- Branch: `codex/ride-companion-v0.5.80`
- Base branch: `main`
- Verified base commit: `54f05bf510b268ee2a8381243d0fc713162f06e6` (`v0.5.79`, build 85)
- Proposed version: `0.5.80`, build 86
- Production release: **not published**. Do not tag `v0.5.80` or publish a GitHub Release without Steven's explicit authorization.
- Source commit and PR: pending push.

## Completed in the working tree

- Replaced the passenger Home welcome-and-shortcuts stack with a compact responsive dashboard for Music, Comfort, Karaoke, Games, configured Wi-Fi, and Rest Mode; added quick comfort and ad controls.
- Made the passenger navigation labeled and responsive, reduced compact-screen space use, hid navigation/media chrome while the keyboard is open, and removed the unconditional keyboard-hide behavior on configuration changes.
- Added a full-screen Guest Wi-Fi screen with a large scannable QR, network name, password reveal/hide, and English/Spanish copy.
- Kept Quiet Ride, Rest Mode, and Pause Ads as separate choices.
- Replaced title-prefix song confirmation with request ID, exact media ID, and newer playback revision checks. The phone now retries an exact playback-snapshot confirmation until the tablet acknowledges it.
- Tightened album-art fallback to require exact media-ID correlation; an uncorrelated notification image is no longer used for the active track.
- Kept artwork separate from high-priority playback state, added bounded sender recovery after dropped playback/art packets, and reduced incomplete BLE transfer timeout to 30 seconds with recovery requests on timeout/eviction.
- Continued fencing stale playback revisions and old BLE generations before changing visible state.
- Added driver-configurable karaoke timing adjustment from 1.5 seconds earlier to 1.5 seconds later, with a reset control. The phone sends the setting with karaoke updates; local timed lyric progression applies it while accounting for playback speed and bounded clock prediction.
- Added debug-only fictional preview screens and emulator instrumentation/screenshot automation for Home, music, offline, Now Playing, karaoke, comfort, games, Info, Wi-Fi, Rest Mode, and driver console/settings. These preview fixtures are excluded from production sources.
- Added a push-branch CI job that, after Android tests, relay typecheck, emulator tests, and screenshot capture pass, builds both APK signing candidates and verifies their certificate fingerprints. It uploads workflow artifacts only; it does not publish a release.
- Bumped app version metadata and changelog to 0.5.80/build 86. Existing two signing certificates remain referenced by the release workflow and are checked against their established fingerprints.

## Files changed

- `.github/workflows/android-ci.yml`, `.gitignore`, `CHANGELOG.md`
- `app/build.gradle.kts`
- `app/src/main/java/com/ridecompanion/app/BridgeProtocol.kt`
- `app/src/main/java/com/ridecompanion/app/KaraokeLyrics.kt`
- `app/src/main/java/com/ridecompanion/app/MainActivity.kt`
- `app/src/main/java/com/ridecompanion/app/PassengerStrings.kt`
- `app/src/main/java/com/ridecompanion/app/PixelBridgeService.kt`
- `app/src/main/java/com/ridecompanion/app/PlaybackSync.kt`
- `app/src/main/java/com/ridecompanion/app/RideMediaListener.kt`
- `app/src/main/java/com/ridecompanion/app/TabletBleClient.kt`
- `app/src/main/java/com/ridecompanion/app/ui/expressive/PassengerBottomDock.kt`
- `app/src/main/java/com/ridecompanion/app/ui/expressive/PassengerKaraokeOverlay.kt`
- `app/src/main/java/com/ridecompanion/app/ui/expressive/PassengerTabScreens.kt`
- `app/src/main/java/com/ridecompanion/app/ui/expressive/PhoneDriverConsole.kt`
- `app/src/test/java/com/ridecompanion/app/KaraokeLyricsTest.kt`
- `app/src/test/java/com/ridecompanion/app/PlaybackSyncTest.kt`
- `app/src/debug/java/com/ridecompanion/app/LauncherPreviewActivity.kt`
- `app/src/debug/AndroidManifest.xml`
- `app/src/androidTest/java/com/ridecompanion/app/PassengerShowcaseSmokeTest.kt`
- `scripts/capture-emulator-screenshots.sh`

## Verification performed so far

- `npm ci` in `relay/`: passed (84 packages installed).
- `npm run typecheck` in `relay/`: passed.
- Screenshot script `bash -n`: passed.
- Android CI workflow YAML parse: passed.
- Signed-candidate workflow shell `bash -n`: passed.
- `git diff --check`: passed on the current tree before commit.
- Required Gradle command was attempted: `./gradlew --no-daemon --stacktrace :app:build :app:testDebugUnitTest :app:lint`. It did not reach Gradle tasks because the environment could not download Gradle 9.9.4 (`Network is unreachable`).
- No local Android SDK, `adb`, or emulator is available. No emulator or physical-device result has been claimed.
- GitHub Actions, emulator screenshots, and signed-candidate artifact: pending branch push.

## Remaining work

1. Finish static review, run `git diff --check`, and commit the implementation.
2. Push `codex/ride-companion-v0.5.80` and open a PR to `main`.
3. Inspect all GitHub Actions results. Download and visually review the emulator screenshot artifact at compact, large-text, Spanish, dark, offline, Wi-Fi, Rest Mode, and driver-settings sizes. Fix any compile, layout, or test failures and push updates.
4. Confirm both candidate APKs pass the existing SHA-256 signer checks and can update their corresponding existing installations. Do not publish them as a production release.
5. Review remaining scope against the request: capture a full screen Now Playing surface if the existing responsive player is insufficient; assess passenger request-state feedback and reset edge cases in emulator; review kiosk/website browsing reset; check Info/local-guide QR behavior. Avoid fabricating unsupported BitChord queue/playback state or current local-business/weather facts.
6. Physical validation remains required on the OnePlus 13 (Android 17, BitChord, Android Auto/head unit) and passenger tablet: rapid skips, repeated titles/different recordings, delayed and interrupted covers, reconnects, karaoke seeking/pausing/playback speed/adjustment, passenger request/reply states, and next-passenger reset.
7. After the source PR and candidate APK review, ask Steven before creating tag `v0.5.80` or publishing the production GitHub release.

## Exact continuation instructions

```text
Continue Ride Companion from `/workspace/scratch/51b288bfe2d2/ride-companion` on branch `codex/ride-companion-v0.5.80`, based on `54f05bf510b268ee2a8381243d0fc713162f06e6`. Read `FREEBUFF-HANDOFF.md` and the current GitHub Actions results first. The target is 0.5.80 build 86. Finish review, push the source branch, open/update the PR, and inspect the emulator screenshots and both signer-verified APK candidate artifacts. Fix failures and update this handoff. Do not create `v0.5.80` or publish a production release until Steven explicitly authorizes it. Do not claim OnePlus 13, Android Auto, BLE, or passenger-tablet testing unless it was actually performed.
```
