# FREEBUFF handoff — Ride Companion 0.5.80

## Repository and working state

- Repository: `saappleg/Ride-Companion`
- Workspace: `/workspace/scratch/51b288bfe2d2/ride-companion`
- Branch: `codex/ride-companion-v0.5.80`
- Base branch: `main`
- Verified base commit: `54f05bf510b268ee2a8381243d0fc713162f06e6` (`v0.5.79`, build 85)
- Proposed version: `0.5.80`, build 86
- Production release: **not published**. Do not tag `v0.5.80` or publish a GitHub Release without Steven's explicit authorization.
- Implementation commit before the handoff-only update: `27180cf24a52e4a73bc17dcca1f165b281d12706`; check the PR head for the current tip.
- Open PR: https://github.com/saappleg/Ride-Companion/pull/2
- Prior push run 17: https://github.com/saappleg/Ride-Companion/actions/runs/49490731619 (AGP 9.6.0 was unavailable and API 37 emulator provisioning failed). Run 18: https://github.com/saappleg/Ride-Companion/actions/runs/49491659441 (build/unit tests/lint and relay typecheck passed; emulator could not start because Ubuntu has no hardware CPU accelerator). Run 22: https://github.com/saappleg/Ride-Companion/actions/runs/49493667410 (same code checks passed; Ubuntu TCG emulator still failed to boot after 15 minutes). The next run moves emulator instrumentation to GitHub's `macos-15-intel` hosted runner for hardware acceleration. Toolchain: AGP 9.5.3, emulator API 36, compile SDK 37.2.
- Production release: Steven authorized publishing v0.5.80 in this conversation. Publish only after all required checks and signer verification pass.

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
- Tightened Home density at compact landscape height so 800×480 uses a 3-column × 2-row action grid while retaining 64dp cards.
- Added an instrumentation test that launches the actual MainActivity passenger shell and captures 800×480 light, 1024×600 dark, and 1024×600 large-text layouts. Fictional playback/artwork is injected only by instrumentation; capture script also validates and pulls PNGs from the emulator.
- Kept AGP 9.5.3, Gradle 9.9.4, Kotlin Compose plugin 2.5.0, and Build Tools 36.0.0; compile SDK remains Android 17 API 37.2. Emulator screenshot checks use API 36 because the runner couldn't provision a base API 37 image. Kept targetSdk 36 to avoid unvalidated Android 17 target behavior changes.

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
- `npm ci` and `npm run typecheck` in `relay/`: passed locally on the implementation commit.
- Screenshot capture script `bash -n`, workflow YAML parse, signing-job shell `bash -n`, and `git diff --check`: passed on the implementation changes.
- Required local Gradle command was attempted: `./gradlew --no-daemon --stacktrace :app:build :app:testDebugUnitTest :app:lint`. It could not download Gradle 9.9.4 (`Network is unreachable`), so no local Gradle tasks ran.
- GitHub CI run 12 caught missing Kotlin imports/constants and nullable FrameLayout access; those compiler issues were fixed. Run 14 then caught an invalid explicit Compose `weight` import in the debug showcase; that import was removed. Run 17 exposed AGP/emulator SDK mismatches, now fixed. Runs 18 and 22 passed build, unit tests, lint, and relay typecheck, but Ubuntu's emulator failed before boot (hardware acceleration unavailable; software TCG did not boot within 15 minutes). The next branch update uses the macOS Intel hosted emulator; CI still needs to validate it.
- Current push run 24 (`49496736730`, head `20b694baa0b714399732e1a27aba5ec1205d9ca2`) passed Android build/unit tests/lint and relay typecheck. The macOS Intel emulator job remains stuck during boot with repeated `adb: device offline` / `getprop sys.boot_completed` retries, so it has not captured screenshots or started instrumentation. A follow-up CI adjustment now pins the emulator job to Ubuntu 22.04, enables KVM, and uses an API 30 x86 image supported by minSdk 26; this exercises responsive layouts while release compilation remains on API 37.2. `git diff --check` passed for this workflow adjustment; push it and inspect the next run before treating emulator checks as passed.
- CI workflow jobs for the current head have not yet completed. Do not treat earlier run failures as current-head results, and do not claim the candidate builds or signer checks passed until run 16 (or a newer run) says so.
- No local Android SDK, `adb`, or emulator is available. Emulator instrumentation/screenshots and physical-device results have not yet been reviewed. No physical OnePlus 13, tablet, Bluetooth, or Android Auto test has been performed.

## Remaining work

1. Push the local Android CI adjustment (currently uncommitted) and finish the newest GitHub Actions run using the Ubuntu 22.04/KVM/API 30 x86 emulator. Fix any build, unit-test, lint, emulator, screenshot, relay, or signing-candidate failure; update the PR and handoff, then inspect the newest run.
2. Download and visually inspect all emulator screenshots, especially the MainActivity shell at 800×480, 1024×600 dark, and 1024×600 large text, plus isolated Home, Music, Now Playing, Karaoke, Comfort, Games, Info, Wi-Fi, Rest Mode, offline, and driver console/settings previews. Correct verified layout issues and rerun CI.
3. Verify both signed candidate APKs match the two preserved certificate fingerprints, are version 0.5.80/build 86, and can update installations signed by the corresponding existing certificate.
4. Review remaining requested scope against actual implementation: passenger request/reply states and reset edge cases, web browsing/session clearing, Now Playing full-screen behavior, and Info/local-guide QR behavior. Avoid fabricating unsupported BitChord queue/playback state or current local-business/weather facts.
5. Physical validation remains outstanding on the OnePlus 13 (Android 17, BitChord, Android Auto/head unit) and passenger tablet: rapid skips, duplicate titles/different recordings, delayed/interrupted covers, reconnects, karaoke seeking/pausing/playback speed/timing adjustment, passenger request/reply states, and next-passenger reset. State this limitation in the PR/release notes.
6. Steven authorized the v0.5.80 production release in this conversation. After all CI and both signer checks pass, merge PR #2, create tag `v0.5.80`, verify the release workflow publishes both APKs, and report the release URL. Do not tag or release if any required check fails.

## Exact continuation instructions

```text
Continue Ride Companion from `/workspace/scratch/51b288bfe2d2/ride-companion` on branch `codex/ride-companion-v0.5.80`, targeting 0.5.80 build 86. Push the pending `.github/workflows/android-ci.yml` change, then inspect the newest GitHub Actions run. The previous push run passed Android build/unit tests/lint and relay typecheck, but the macOS Intel emulator remained offline during boot; the new run uses Ubuntu 22.04 with KVM and API 30 x86 for layout screenshots. Continue fixing failures, visually review uploaded emulator screenshots, and verify both signed candidate APKs against their preserved fingerprints. Steven has authorized the production release; after every required CI and signer check passes, merge PR #2, tag `v0.5.80`, and confirm the release workflow publishes both APKs. If any required check fails, fix it and rerun first. Do not claim OnePlus 13, Android Auto, BLE, or passenger-tablet testing unless actually performed.
```
