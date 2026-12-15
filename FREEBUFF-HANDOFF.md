# FREEBUFF handoff — Ride Companion 0.5.80

## Repository and working state

- Repository: `saappleg/Ride-Companion`
- Workspace: `/workspace/scratch/51b288bfe2d2/ride-companion`
- Branch: `codex/ride-companion-v0.5.80`
- Base branch: `main`
- Verified base commit: `54f05bf510b268ee2a8381243d0fc713162f06e6` (`v0.5.79`, build 85)
- Proposed version: `0.5.80`, build 86
- Production release: **not published**. Steven explicitly authorized v0.5.80 in this conversation; publish only after required CI and both signer checks pass.
- Current pushed GitHub branch head before the pending large-text/contrast correction: `9368211bdb08cffb5e07f07e6e0d437b9b42b549`; local checkout contains screenshot-reviewed fixes that still need to be committed and pushed.
- Open PR: https://github.com/saappleg/Ride-Companion/pull/2
- Prior push runs 17, 18, and 22 surfaced AGP/emulator provisioning and acceleration issues; build/unit tests/lint and relay typecheck passed on runs 18/22, but Ubuntu software emulation did not boot. Run 24 (`49496736730`, macOS Intel) also remained ADB-offline during emulator boot and produced no screenshots. Run 26 (`49500147841`) passed Android build/unit tests/lint and relay typecheck; Ubuntu 22.04/KVM/API 30 x86 booted and the real MainActivity screenshot test passed, but one showcase test did not scroll to “Reset timing.” Run 28 (`49501996135`, head `51c67452999ce2a938f6046cc40c4f2d83657af6`) passed build/unit tests/lint and relay typecheck, and MainActivity instrumentation passed; the raw test swipe started over fixed bottom controls and failed to reveal “Reset timing.” Run 30 (`49503316686`, head `5f69cfabdba8095a0770b14fa96ac44273a7d378`) passed Android build/unit tests/lint, relay typecheck, and the MainActivity responsive screenshot test, and 4/5 showcase tests passed. Run 32 (`49504734563`, head `e287068e886492958cba489c098ea2f7437e57ec`) passed build/unit tests/lint, relay typecheck, all six instrumentation tests, and the scroll-to-timing assertion. Screenshot export then failed: the three MainActivity PNGs were stored in app-private storage, but Gradle had removed the package before the script's `run-as` command; preview captures also showed the emulator launcher because the app was absent. Artifact `16861283934` contains the logs and malformed/mis-captured images. The pending fix installs the debug APK before preview captures, verifies preview launch status, and saves the actual MainActivity screenshots to shared Pictures through MediaStore so ADB can retrieve them after instrumentation cleanup. Next push should trigger another run.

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
- Screenshot review of run 35 found two compact-layout issues: light-mode Previous/Next icons were nearly invisible, and the high-text-scale compact player stacked into an overly tall block. The working tree now uses theme-aware transport icon colors, keeps the compact player in one row on landscape windows ≥480dp, and chooses Home grid columns by available width rather than multiplying the column threshold by font scale. Regression coverage now targets 800×480 at the app's actual maximum text size (1.45×).
- Kept AGP 9.5.3, Gradle 9.9.4, Kotlin Compose plugin 2.5.0, and Build Tools 36.0.0; compile SDK remains Android 17 API 37.2. The UI runner now uses an API 30 x86 image (above minSdk 26) for layout instrumentation; production compilation stays on API 37.2. Kept targetSdk 36 to avoid unvalidated Android 17 target behavior changes.

## Files changed

- `.github/workflows/android-ci.yml`, `.gitignore`, `CHANGELOG.md`
- `FREEBUFF-HANDOFF.md`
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
- `app/src/androidTest/java/com/ridecompanion/app/MainActivityResponsiveShellScreenshotTest.kt`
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
- GitHub CI run 12 caught missing Kotlin imports/constants and nullable FrameLayout access; those compiler issues were fixed. Run 14 caught an invalid Compose `weight` import in the debug showcase; that import was removed. Run 17 exposed AGP/emulator SDK mismatches, now fixed. Run 24 failed before instrumentation because the macOS emulator stayed ADB-offline. Run 26 confirmed the Ubuntu 22.04/KVM/API 30 emulator boots: Android build/unit tests/lint and relay typecheck passed, the MainActivity screenshot test passed, and 4 of 5 passenger showcase tests passed; the last test did not scroll before checking “Reset timing.”
- Run 32's Android build/unit tests/lint, relay typecheck, all six instrumentation tests, and driver timing assertion passed. The screenshot script ran but failed to export the real MainActivity captures because the instrumentation task removed the app package before `run-as`; its preview launch commands also proceeded to capture the launcher without checking launch status. The pending capture fix installs the debug APK, checks preview launches, and uses MediaStore to expose the three actual MainActivity screenshots for ADB pull. The run32 artifact must not be treated as valid UI evidence; visual screenshot review and signed candidates remain pending.
- Run 34 (`49506485525`, push, commit `9368211bdb08cffb5e07f07e6e0d437b9b42b549`) passed Android build/unit tests/lint, relay typecheck, all emulator instrumentation/screenshots, and both signed candidate builds. The candidate job verifies package `com.ridecompanion.app`, version 0.5.80/build 86, and the existing signer fingerprints before uploading artifact `16862514247`; job success confirms both configured signer checks passed. Run 35 (`49506494392`, pull request on the same commit) passed Android, relay and emulator screenshot jobs. Screenshot artifact `16862423502` contains valid captures. Visual review found the two UI issues now being fixed; these emulator images use fictional data and are not physical-device testing.
- No local Android SDK, `adb`, or emulator is available. Hosted emulator instrumentation and screenshots are being used; screenshots have been visually reviewed. No physical OnePlus 13, tablet, Bluetooth, or Android Auto test has been performed.

## Remaining work

1. Commit/push the large-text and contrast correction plus this handoff, then inspect the newest GitHub Actions run on Ubuntu 22.04/KVM/API 30 x86. Fix any build, unit-test, lint, emulator, screenshot, relay, or signing-candidate failure; inspect the exact failing test/report before editing.
2. Download and visually inspect new emulator screenshots, especially the actual MainActivity shell at 800×480 with enlarged text and the 800×480 Home preview, plus Home, Music, Now Playing, Karaoke, Comfort, Games, Info, Wi-Fi, Rest Mode, offline, driver console, and scrolled karaoke timing settings.
3. Verify both signed candidate APKs match the two preserved certificate fingerprints, are version 0.5.80/build 86, and can update installations signed by the corresponding existing certificate.
4. Review remaining requested scope against actual implementation: passenger request/reply states and reset edge cases, web browsing/session clearing, Now Playing full-screen behavior, and Info/local-guide QR behavior. Avoid fabricating unsupported BitChord queue/playback state or current local-business/weather facts.
5. Physical validation remains outstanding on the OnePlus 13 (Android 17, BitChord, Android Auto/head unit) and passenger tablet: rapid skips, duplicate titles/different recordings, delayed/interrupted covers, reconnects, karaoke seeking/pausing/playback speed/timing adjustment, passenger request/reply states, and next-passenger reset. State this limitation in the PR/release notes.
6. Steven authorized the v0.5.80 production release in this conversation. After all CI and both signer checks pass, merge PR #2, create tag `v0.5.80`, verify the release workflow publishes both APKs, and report the release URL. Do not tag or release if any required check fails.

## Exact continuation instructions

```text
Continue Ride Companion from `/workspace/scratch/51b288bfe2d2/ride-companion` on branch `codex/ride-companion-v0.5.80`, targeting version 0.5.80/build 86. Latest pushed commit: `9368211bdb08cffb5e07f07e6e0d437b9b42b549`; current working tree has uncommitted visual fixes in `PassengerBottomDock.kt`, `PassengerTabScreens.kt`, `PassengerShowcaseSmokeTest.kt`, `MainActivityResponsiveShellScreenshotTest.kt`, `scripts/capture-emulator-screenshots.sh`, and this handoff. Run 34 (`49506485525`, push) passed Android build/unit tests/lint, relay typecheck, emulator instrumentation/screenshots, and both signed candidate builds; the workflow validated package `com.ridecompanion.app`, version 0.5.80/build 86, and the two existing signer fingerprints. Candidate artifact: `16862514247`. Run 35 (`49506494392`, PR) passed Android, relay and emulator screenshot jobs. Visual review of artifact `16862423502` found (1) Previous/Next icons had ~1.05:1 contrast in the light compact media bar, and (2) 800×480 high-text-scale stacked the player and used too few Home columns, hiding primary shortcuts below the first screen. The local corrections apply theme `onSurface` icon tints, retain a single-row media bar on landscape windows ≥480dp, and choose 3 Home columns at compact 800dp independently of font scale. Regression coverage sets the compact Home showcase to the actual maximum passenger scale of 1.45 and adds a real MainActivity shell screenshot/assertion at 800×480 with extra-large text; the screenshot script exports that new file. `git diff --check` and `bash -n scripts/capture-emulator-screenshots.sh` currently pass. Push these fixes and wait for fresh build/unit/lint, relay, emulator/screenshot and signer candidate jobs. Download and visually inspect the new screenshots, especially the compact large-text shell. Once all checks and screenshot review pass, merge PR #2, create the `v0.5.80` tag and verify the GitHub release contains both APKs. Steven authorized release publication. Do not claim physical OnePlus 13, tablet, Bluetooth or Android Auto testing unless performed.
```
