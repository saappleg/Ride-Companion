# Ride Companion

Ride Companion is a native Android passenger launcher for a rideshare tablet, paired with the driver's Android phone. Music runs on the phone through Android Auto. For tablet search and song selection, install the separate **BitChord for Ride Companion** build (`com.ridecompanion.bitchord`); the official BitChord app can remain installed beside it. The tablet and phone communicate over Bluetooth Low Energy, so the tablet does not need the phone hotspot. When both also have internet, Ride Companion uses an encrypted relay link for the same phone-to-tablet traffic and falls back to Bluetooth automatically if the internet link drops.

## Build and install

Open the repository root in Android Studio and build the debug variant, or run:

```sh
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The project uses the Gradle wrapper, AGP 9.4.1, Kotlin 2.5.0, compile SDK 37.2, min SDK 26, and target SDK 35. Install Android SDK 37.2 and use JDK 17 or newer. The Android 17 QPR2 backdrop effect is runtime-gated; older tablets retain the warm/dark surfaces and a translucent fallback.

The repository intentionally excludes device-specific debug signing keys. A locally built debug APK may need the same signing key as an existing installation before Android will install it as an update.

The phone music remote is included only when `RIDE_COMPANION_MUSIC_RELAY_URL` is set to the deployed HTTPS `workers.dev` origin during the build. Debug builds without it show a clear unavailable state and do not display a scan prompt. The release workflow requires the repository Actions variable with that name. The relay deployment workflow deploys on pushes to `main` only when `RIDE_COMPANION_MUSIC_RELAY_DEPLOY_ENABLED` is set to `true`; it also needs `CLOUDFLARE_API_TOKEN` and `CLOUDFLARE_ACCOUNT_ID` Actions secrets. It writes the public relay origin to `RIDE_COMPANION_MUSIC_RELAY_URL`. Cloudflare must have a `workers.dev` subdomain enabled. The current relay is deployed at `https://ride-companion-music-relay.sapplegater.workers.dev`; when the enable variable and Cloudflare Actions credentials are set, relay changes pushed to `main` deploy automatically.

Karaoke mode opens from the tablet's media panel. Enable synced lyrics in BitChord on the OnePlus 13 and choose a lyrics source; the tablet then reads BitChord's own timing data and aligns the current line and word highlights with playback position. The OnePlus 13 continues to play audio through Android Auto; Ride Companion does not move playback to the tablet or change the car's audio connection. Word highlighting follows word and syllable timestamps when the selected lyrics provider supplies them; line-only sources remain clearly labeled as line-synced.

## GitHub releases and app updates

Stable releases use tags matching the app version, such as `v0.5.50`. Pushing a matching tag builds and publishes signed APKs on the [GitHub Releases page](https://github.com/saappleg/Ride-Companion/releases). The release carries one APK for each existing signing certificate; the app selects the matching asset so the phone and REVVL tablet can update without uninstalling. GitHub Actions needs `ANDROID_SIGNING_KEYSTORE_BASE64` (5389 key), `ANDROID_SIGNING_ALT_KEYSTORE_BASE64` (0bc8 key), `ANDROID_SIGNING_STORE_PASSWORD`, `ANDROID_SIGNING_KEY_ALIAS`, and `ANDROID_SIGNING_KEY_PASSWORD`. Keep both keystores and their passwords in Actions secrets, never in the repository. Keep the package name and signing keys unchanged so Android can update existing installs.

Ride Companion checks for a newer release at startup and on a low-frequency background schedule. When it finds one, it validates the package, version and signing certificate before offering the update. The phone or tablet downloads the APK and opens Android's package installer; tap **Install** to finish. Android requires that confirmation for sideloaded apps, and the first update may ask you to allow Ride Companion to install apps from this source. A denied notification permission can delay the update notice until notifications are enabled.

To publish a later release, increment both `versionCode` and `versionName` in `app/build.gradle.kts`, update this changelog, commit the changes, create a matching `v<versionName>` tag, and push the tag. When a maintainer cannot push a tag directly, a reviewed change to `.github/release-request.json` on `main` is an alternative one-shot request (`{"tag":"v0.5.91","versionCode":97}`). Both fields must match the source exactly. Only a main push changing this marker or a normal matching tag push starts the release. The workflow runs tests/lint, checks the configured compatible relay, verifies both original APK signers and package/version, then creates a missing tag at the exact built commit using the existing Actions token. It never moves existing tags or replaces published assets; an already complete matching release is skipped, and a conflicting tag/draft/incomplete release requires review. The signed APKs are uploaded as a draft and checked before public publication. To request another version, deliberately update both fields in the marker in the reviewed release change; unrelated commits do not start a release. If a device was installed with another signing key, add that key as a compatible release asset and Actions secret. Removing a signing key requires a one-time uninstall/reinstall on devices that use it.

## Material 3 Expressive foundation

The tablet Home, Music, Comfort, Fun and Info tabs use Compose Material 3 Expressive with Ride Companion's forest green, warm cream, photo-led welcome page, and Android Auto charcoal dock. The adaptive layout follows Google's publicly described Android Auto direction for glanceable content and varied display sizes; it is not a copy of an unpublished CIELO specification. Music, comfort requests, profile, settings and games continue to call the existing app logic; the Fun lobby launches the existing offline games and high-score board. The native ad screensaver remains separate and keeps its local ad rotation, QR cards, dimming and presence behavior.

The left rail follows the supplied Android Auto reference: phone-link status sits above the local time, followed by icon-only Home, Music, Comfort, Fun, and Info sections. A grid button at the bottom opens only the fixed website mini-apps enabled in private driver setup. YouTube is enabled by default; The Weather Channel is optional. Each mini-app starts at its own site and restricts navigation to that site's HTTPS hosts. The Weather Channel asks for approximate location only when a rider opens it, after an in-app disclosure; the provider receives the location and Ride Companion does not store it. There is no arbitrary URL field and no external app launcher. Closing a mini-app or resetting for the next rider returns to Home and clears browsing data. A frosted media panel beside the rail shows album art, playback, brightness, text size, language, and rest controls. It adapts to available width and passenger text size. Its charcoal surface and media capsule use crisp contrast; the rest of the app retains its restrained frosted surfaces. Native backdrop blur is available only on Android 17 QPR2 (API 37.2) and above; Android 14 and other older versions use a high-contrast translucent surface. Material 3 components expose loading, empty and error states for music search. Artwork loads off the UI thread from a small allowlist of HTTPS image hosts, with download and image-size limits; transient now-playing artwork failures receive a small, capped retry schedule. The phone-to-tablet bridge handles connection and playback commands, with retry and reset behavior designed to recover from interrupted delivery. Bluetooth is always the pairing channel and warm backup; the optional internet link (see below) carries the same traffic when both devices are online.

The side media panel also includes a per-passenger phone remote. Riders scan its QR only after the tablet's secure connection is ready and use their own mobile data; they do not join the tablet hotspot. The tablet still reaches BitChord through the existing Bluetooth bridge. The remote can search and browse BitChord songs, artists, albums, and playlists, view bounded album-art thumbnails, choose play-now or queue, and use previous/play-pause/next. The browser sends only those music commands and receives current music state; it has no driver settings, profile, or rider-name controls. Tablet and phone encrypt each message with AES-GCM before sending it through a Cloudflare Worker and SQLite Durable Object. The relay forwards opaque encrypted frames and stores only room expiry, revocation state and timestamp, and a hash of the tablet's revoke capability. Each passenger reset revokes the old room and creates a new QR/key; sessions expire after six hours and ended-room records are cleaned up after 12 hours. A rider reconnect requests a fresh snapshot; ended links stop retrying and require the current QR.

Drivers can optionally enter a guest Wi-Fi network in the PIN-protected tablet setup. The password is encrypted with Android Keystore, the QR is generated locally, and Ride Companion does not request Wi-Fi permission or read credentials from Android's saved networks. Riders can open the network name, password, and QR from Home or Comfort. Weather mini-app location is separate and requested only when the enabled Weather site is opened. **Next passenger** leaves the driver's Wi-Fi setup in place.

## Tablet ads and internet bridge

All bundled tablet ad videos (Pet Care by Steven, Steadlane, DueVinci, and the ad-space house ad) share the Steadlane end-card layout: a flat light card with a brand row, headline, short description, offer rows, the website address, and a QR tile. Fresh installs load the bundled ads in rotation while keeping existing selections and explicit clearing respected. The **Put your business here.** house ad links to the relay's `/advertise` page, so its QR is generated on the tablet from the configured relay origin.

The `/advertise` page sells monthly tablet ad placement through Steadlane's Stripe account using two Stripe Payment Links: **$10 / month — You provide the ad** (the business sends the image or video to play) and **$20 / month — We create the ad** (we design the ad from the business details). Stripe handles billing, the charge appears as Steadlane, and the page lists the submission steps and cancellation terms. The links and the page are served by the relay Worker; the current deployed Worker must be redeployed before `/advertise` and the internet bridge become live.

The internet bridge reuses the same relay Worker and the existing Bluetooth JSON bridge payloads. After normal Bluetooth pairing, the phone shares a random room ID, access token, and AES-256-GCM key once over Bluetooth; the phone opens `/bridge/<roomId>?role=phone` and the tablet opens the same room with `role=tablet`. The relay forwards opaque encrypted envelopes, sends the phone plaintext tablet presence updates, and tells the tablet when the phone leaves; it stores only the token hash until the room expires after 30 days. The tablet prefers the internet link when it is up and keeps Bluetooth paired as backup. If the internet link drops, the tablet switches back to Bluetooth, requests a fresh playback snapshot, and shows the stored connection state; if Bluetooth is not ready, it reports the phone as disconnected until Bluetooth reconnects. The phone keeps sending the same state, music, karaoke, profile, reset, and request payloads over whichever transports are connected.

## Version 0.5.66 — Passenger reset recovery

- Persists reset progress so an interrupted tablet reset resumes the browser-data purge without clearing a later rider's state. Overlapping cleanup is serialized, recent completed IDs are retained, and the phone receives success only after that command's browsing data is removed.

## Version 0.5.65 — Passenger side rail, website launcher, and queue choices

- Moves passenger section navigation to a compact icon-only left rail with Bluetooth status and time above the sections. A bottom grid button opens the driver-enabled website mini-apps; the dock keeps media and display controls.
- Keeps YouTube inside an allowlisted WebView and adds The Weather Channel as an optional site. Weather requests approximate location only after disclosure and only when opened. Both views block navigation outside their approved HTTPS hosts; closing or resetting clears browsing data and returns to Home.
- Adds optional guest Wi-Fi sharing from Home and Comfort. The driver enters the SSID and password in private tablet setup; Ride Companion encrypts the saved values with Android Keystore and builds the connection QR on-device.
- Lets a rider choose **Play song now** or **Add to queue** for a playable search result. Queue requests use BitChord's authorized Ride Companion command and return a confirmation or timeout message.
- Adds standard Media3 Next and Previous fallbacks when the stricter adjacent-media-item commands are unavailable.

The website mini-apps, location prompt and reset behavior, as well as BitChord queue insertion and skip behavior, still need verification on the actual tablet and phone. The internal browser requires internet access and intentionally blocks sign-in pages and navigation outside the selected site's allowlist.

## Version 0.5.64 — Better offline games and brand-led ads

- Separates the 10,394-question English workbook from scored multiple-choice trivia. Riders can play it as an offline write-in practice round with answer checking and pass, while authored trivia keeps four clear answer choices.
- Adds four sourced reasoning questions. The four bilingual topics now have 17 questions each, stable IDs across mixed and topic rounds, balanced subject selection, explanations, and source links.
- Gives Word Scramble first-letter help, skip, and first-try scoring. Memory Match has more symbols, longer mismatch reveals, and spoken card and match feedback. The game lobby has clearer choices and less repeated copy.
- Rebuilds the Pet Care, Steadlane, and DueVinci videos around their own brand marks and visual systems, with corrected service wording and QR destinations.
- Removes WhiskerField’s bundled ad and drops its legacy saved entries on upgrade; custom rider-selected ads and Hytch-to-Steadlane migration remain.

## Version 0.5.63 — Adaptive passenger layout and bridge recovery

- Adapts the tablet Home and Android Auto-style dock to display size and larger text while preserving passenger navigation and media controls.
- Presents game choices as full-width vertical controls and uses the established evergreen accent in the trivia topic picker.
- Removes the duplicate phone reset button while keeping the pinned **Next passenger** action.
- Improves Bluetooth reset-command retry and acknowledgement handling, and keeps music playback and artwork status aligned with the connected BitChord player.
- Keeps a readable destination on ad QR cards when the display cannot fit a scannable code.

## Version 0.5.57 — Passenger search and game refinements

- Keeps artist, album, playlist, and song categories intact from BitChord search through the tablet results.
- Loads and briefly caches cover art from BitChord's HTTPS artwork links without delaying the initial search results. Failed searches can be retried without scanning the private driver library.
- Stacks trivia topics and answers into large full-width choices and includes the MET Norway weather credit and safety note with Home weather.
- Announces comfort request status and driver replies to TalkBack, and restores the translucency of the frosted dock on Android 17 QPR2.

## Version 0.5.56 — BitChord tablet search

- Install the compatible [BitChord for Ride Companion release](https://github.com/saappleg/BitChord-Ride-Companion/releases) on the driver's phone. Its separate package keeps the official BitChord installation and its app data untouched.
- The compatible build allows the Ride Companion phone app to browse and search BitChord's Media3 library. The tablet can search songs and available album, artist, and playlist results, open collections, view supplied cover art, and select tracks for playback. The phone remains the playback device and Android Auto remains the car audio route.
- Passenger search supports the keyboard Search action, replacing an in-flight query with a newer one, paging through additional results, and retrying a failed request. A selected track shows a starting state while the phone confirms playback.
- The connection uses BitChord's MediaLibraryService and Media3 player commands. It does not simulate taps or use Accessibility automation. The fork authorizes the Ride Companion package for this integration and retains system and Android Auto media controls.

The phone and tablet still need a real-device check for Bluetooth pairing, search categories, cover art, and selected-track playback. The two APKs can be built locally with the Gradle wrapper; published updates are available through their respective GitHub releases.

BitChord and this compatible fork remain under GPLv3, with the upstream source credited in the fork. The [BitChord project notice](https://github.com/kushagrasinghx/BitChord#disclaimer--legal-notice) describes the client as intended for personal research, educational, and fair-use purposes. The [YouTube Terms of Service](https://www.youtube.com/t/terms) describe listening as personal, non-commercial use unless otherwise authorized. This integration does not grant content or public-performance rights; confirm the applicable terms before using it for passenger playback during paid rides.

## Version 0.5.49

- Sends MySpoti song selections through its `playFromMediaId` media-session callback and reports an error if the selected track does not start.

## Version 0.5.48

- Replaces Yuma-specific playback, search, artwork and setup with MySpoti support. Ride Companion connects to MySpoti's media browser service for browsing, search and song selection while MySpoti continues to play through Android Auto.
- Removes the Yuma Accessibility service and setup flow. Playback controls and notification artwork use MySpoti's media session and notification; no Accessibility grant is needed.
- Updates passenger search, quick-pick translations, phone setup guidance and notification-access explanations to MySpoti.
- MySpoti's browse/search service still needs validation on the driver's phone and tablet. Library items, search behavior and playback depend on the capabilities MySpoti exposes while its session is active.

## Version 0.5.47 (previous release)

- Phone setup, Bluetooth pairing, Yuma guidance, and permission explanations use device-neutral wording for Android phones.
- Home adds direct **Pause ads this ride** and **Rest mode** controls, with quiet mode synchronized with Comfort.

## Version 0.5.46

- Native song IDs use Yuma's connected Media3 browser to set the provider item, prepare it and request playback. Unsupported commands, stale selections and unavailable items produce a visible error instead of silently doing nothing.
- Native search uses one bounded result fetch per requested page rather than repeatedly asking Yuma to search. The connection reports advertised library and player capabilities for diagnosis.
- The Accessibility fallback reuses a visible matching song, waits for delayed search results, scrolls the vertical result list, excludes query and mini-player controls, and confirms matching playback before reporting success. It preserves a provided subtitle when matching the selected item. Reconstructed searches rewind the result list once with a fixed work limit, so a previous search's scroll position cannot silently skip earlier results.
- Passenger selections show persistent Starting feedback with a timeout. Playable songs take the play action even when a provider also flags them as browsable; collections keep their browse action.

The Pixel's Yuma 1.2.0-Beta.4 advertises native search and playback commands, but its search results omit required `isBrowsable` metadata. The resulting exception cancels later library requests. A [Yuma source patch](yuma-native-fix/README.md) passed native song search and playback in a separate installation, including a temporary tablet-to-Pixel check. The regular bridge and original player were restored after testing, so Accessibility remains the current fallback. See [native fix results](yuma-native-fix/qa/validation.md) and [0.5.46 validation notes](qa/0.5.46/validation.md).

## Version 0.5.45

- Music uses a compact now-playing card with controls in the dock popup. Search text, filters and results survive display changes; **Show more results** adds to the existing list. Saved quick picks return when the Music tab is rebuilt.
- Now-playing covers handle artwork arriving after track text in Yuma's media metadata or notification. Image encoding runs on bounded background workers, and stale covers are discarded. Bluetooth reconnect cleanup clears incomplete transfers and outdated commands before retrying; BLE server callbacks are serialized and ignore replaced-server events.
- Source-less notification updates keep a matching cover. Playback errors show a short explanation while retry and skip remain available. Yuma's Search navigation accepts labels inside tappable parent controls, and passenger error messages direct riders to their driver for help.
- Trivia measures active play, stops timing at completion, and guards against rapid taps skipping questions. Trivia and word scramble finish their unseen-content cycles before repeating. Memory reveals survive pause/recreation, score-name drafts survive display changes, and dialogs dismiss safely. Trivia answers expand for larger text; partially solved difference puzzles ask before clearing progress.
- Games and high scores use the launcher's full-screen behavior, including score-name and restart dialogs.
- Ad images retain detail within a bounded decode size, and video layout preserves the full frame. Playback monitoring advances past stalled videos. QR cards offer **Keep QR on screen** and **Continue ads**; face detection stays paused while a QR card is visible. Camera sessions, frames and reusable buffers are cleaned up as the screensaver pauses or closes.

Long-running camera and thermal behavior, and scanning tablet QR codes with a physical phone, still require hardware validation. Yuma's Accessibility fallback supplies search labels and actions, but cannot supply search-result cover images.

## First setup

1. On the phone, install **BitChord for Ride Companion** from its release page, open it, connect Android Auto, and start playback once. The official BitChord app is not a compatible tablet-search target. In Ride Companion, tap **Start / retry phone bridge**. The app requests Nearby devices permission with Android's in-app permission dialog and reports whether it is starting, advertising, paired or needs attention.
2. Optionally enable Notification access for richer BitChord playback-status/artwork sync and automatic ride-end reset. Tablet search and song playback work without it. Android requires you to confirm this protected grant in system settings; Ride Companion explains why and opens the notification-listener page. Request-alert notification permission is separate and optional.
3. Return to Ride Companion after granting Notification access; the phone bridge starts automatically. If permissions are denied, tap **Start / retry phone bridge** again after changing your choice.
4. Keep BitChord for Ride Companion connected to Android Auto and active on the phone. Tablet browsing and search require its MediaLibraryService to be available.
5. On the tablet, tap **Info** seven times to open private driver setup, create or enter the driver PIN, then tap **Pair with phone** and enter the pairing code shown on the phone. Pairing is remembered for later rides. Optionally enter a guest Wi-Fi network in the same private setup panel; the tablet generates its QR locally.
6. On the phone, tap **Next passenger · reset tablet** once to confirm the two devices are paired. You can also use **Next passenger** from Ride Companion's persistent phone notification. Optionally turn on **Reset on a ride-end notice** on the phone.
7. Optionally set Ride Companion as the tablet's Home app.
8. On the phone, **Edit passenger-facing profile** lets you set the display name, welcome note, local favorite and optional weather city override. Leave the weather city blank to use the phone's location automatically. **Edit local recommendations** adds up to two more places, and **Set quick BitChord picks** configures three rider-facing saved searches.

## Rider-name welcome

Expand Ride Companion's ongoing phone notification, tap **Set name**, and enter the passenger's first name. Ride Companion does not need to be in the foreground, but its phone bridge service must be running. If the tablet is disconnected, the phone keeps the name and syncs it when the tablet reconnects. The tablet displays only the first name; if none is entered, it shows the generic **Welcome** greeting. Tap **Next passenger** after the rider exits; the phone clears the name after the tablet confirms the reset. Ride Companion does not request Accessibility access to read Uber or Lyft screens for a name.

On Android 16 (API 36) and later, the phone requests a promoted Live Update while a passenger name is set. The update ends when **Next passenger** is confirmed by the tablet. In Ride Companion's **Connect** tab, **Live Updates** shows whether promotion is allowed and opens Android's settings. If the phone has no dedicated Live Updates settings page, Ride Companion opens its app notification settings and reports that limitation. The regular ongoing bridge notification remains available if the phone does not support promotion or Android/OnePlus does not allow it; confirm the promoted display on the actual phone before relying on it.

## Between passengers

After the rider exits, tap **Next passenger** on the phone setup screen or its ongoing notification. If **Reset on a ride-end notice** is enabled, Ride Companion checks only explicit completion wording in Uber Driver and Lyft Driver notices on the phone. It tracks notification updates locally, stores no notice text and transmits none. These apps may not post a matching notice for every ride, so detection is best-effort and the manual reset remains available. If the tablet was offline when a ride-end reset was queued, Ride Companion clears the queued action on reconnect and asks the driver to confirm the passenger exited before tapping **Next passenger**. The tablet reconnects with a capped backoff while its app remains open.

The tablet clears the previous rider's comfort selections and request state, leaves ad/rest screens, and resumes its configured ad screensaver. The next rider can use saved BitChord picks and make fresh selections. BitChord playback, pairing, driver profile, local recommendations, weather settings and selected ad media stay in place. The Octopus tablet continues to handle the live route.

## Passenger features

- A left passenger rail shows phone-link status, the local time, and Home, Music, Comfort, Fun and Info. Its bottom grid opens only driver-enabled website mini-apps. A separate Android Auto-inspired bottom dock keeps album art, playback, brightness, text size, language and rest mode available. Tap the now-playing area for a compact media popup; its artwork follows BitChord's media session or current media notification, and Browse opens the available library.
- Optional guest Wi-Fi sharing is available from Home and Comfort. Riders see the SSID, password, and a locally generated QR; credentials are set in PIN-protected driver setup and encrypted on the tablet.
- Home uses photo cards, short labels and current BitChord playback for quick access to passenger features. The photos are stored in the app, so they load offline.
- Browse and search BitChord's Media3 library for songs and available album, artist and playlist results; open collections, select tracks and use playback controls while audio continues through Android Auto. Ride Companion uses the exported media service and does not use an Accessibility service.
- Rounded, raised passenger buttons use visible tap feedback and selected states throughout the launcher and games.
- Comfort opens with one-tap charger, luggage and stop requests, followed by music, conversation and temperature preferences. Preferences stay local until the rider taps **Send preferences**. Each sent item gets one driver notification and a clear delivery result; changing or clearing a choice does not send surprise notifications. Requests use Android Auto messaging notifications with voice reply and mark-as-read actions; the reply returns to the tablet over Bluetooth and appears in Comfort until the next passenger reset.
- An editable driver profile and local favorite, configured on the phone and sent to the tablet over Bluetooth.
- Optional local current weather, a short weather tip, the next 7 hours, and a 7-day forecast. Weather uses MET Norway Locationforecast and the phone's approximate location automatically; leave the weather city blank in the phone profile to use the current location, or enter a city to override it (city lookup uses Android's built-in geocoder). MET Norway's API is free to use, including for paid apps and ads, under CC BY 4.0 with attribution and needs no API key. Requests identify the app, send coordinates with at most four decimals, and wait for the provider's Expires time (at least 30 minutes, with a 3-hour fallback). **Refresh local weather** checks for new weather only after that window. Only the weather summary, forecast, and refresh time are sent to the tablet. Current conditions expire on both devices after 6 hours. The passenger weather card credits **Weather data by MET Norway (CC BY 4.0)** and displays the safety disclaimer. Rain percentages appear where the provider supplies precipitation probability. See [MET Norway terms](https://docs.api.met.no/doc/TermsOfService.html), [Locationforecast docs](https://api.met.no/weatherapi/locationforecast/2.0/documentation), and [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
- Five offline games: trivia, brain break, find the differences, memory match and word scramble. The Fun page uses a responsive game lobby with a distinct launch control for each game and a separate high-scores action. Scored trivia has a mixed round or one of four source-cited topics: space and science, animals and nature, places and engineering, and books and culture. Each topic has 17 questions in English and Spanish, with explanations and source links. Classic trivia contains 250 authored English and 250 authored Spanish questions. A separate English write-in practice round draws from the 10,394-question workbook without inventing multiple-choice distractors; it checks typed answers offline, allows a pass, and does not enter the high-score board. The total is 10,712 English and 318 Spanish questions across the scored and practice modes. Trivia and word scramble track used content locally so questions and words cycle before repeating. The games need no Wi-Fi, account or runtime permission.
- A local high-score board ranks all five games. When a score qualifies, riders can add a first name and last initial or save it as Guest. The board says names are visible to future riders; scores expire after 90 days.
- Screen-reader controls for the visual difference game; passenger controls use large touch targets and describe music choices.
- English and Spanish passenger UI, larger text, adjustable screen brightness and a one-tap night-brightness setting.
- The brightness control in the bottom dock opens four presets and a fine-adjustment slider.
- Rest mode dims the tablet until a passenger taps to return.
- A local ad screensaver that rotates images and muted videos selected from tablet storage after an idle delay, starts a new session on a different ad from the last session when multiple ads are selected, then dims the display after three minutes. A video is counted as shown after it finishes. It does not use a network ad account.
- Three offline video ads use separate brand-led visual treatments: Pet Care by Steven's indigo service identity, Steadlane's direct-booking invitation to ride with Steven, and DueVinci's study-planner interface. The Steadlane video and QR card link to `steadlane.now` and make clear Uber and Lyft remain available. QR cards use matching brand marks and keep a readable website link when a code will not fit. Old WhiskerField entries are removed on upgrade. Hytch entries still migrate to Steadlane, and rider-selected media stays in the rotation. **Add my business videos** and **Choose ads** are available in private driver setup. Local images and videos can be added without replacing existing selections; the rotation can hold up to 60 items.

## Weather provider terms

Ride Companion uses MET Norway's Locationforecast API (api.met.no) for current conditions, the next 7 hours, and the 7-day forecast. MET Norway's data is free to use for any purpose, including paid apps and ads, under the CC BY 4.0 licence with attribution. No API key is needed. The app identifies itself in the User-Agent header, sends coordinates with at most four decimals, and caches responses until the provider's Expires time. City search uses Android's built-in Geocoder. The passenger weather card credits **Weather data by MET Norway (CC BY 4.0)** and shows the safety disclaimer. See the [Locationforecast documentation](https://api.met.no/weatherapi/locationforecast/2.0/documentation), [terms of service](https://docs.api.met.no/doc/TermsOfService.html), [FAQ](https://api.met.no/doc/FAQ), and [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

## Scope and notes

- Ride Companion does not combine or replace Uber, Lyft, or Mystro, and does not access their accounts or private app storage. Keep trip offers, decisions, and driver workflows in their existing apps. The passenger welcome uses a first name entered by the driver in Ride Companion's ongoing notification; it does not read ride-share app screens. Ride Companion handles the passenger tablet experience and optional local ride-end reset. Route display is handled by the Octopus tablet's existing feature.
- The tablet and phone pair directly over Bluetooth. Weather uses the phone's existing internet connection; the tablet does not need a hotspot.
- The phone requires Nearby devices permission for the BLE bridge. Request-alert notifications are optional; Notification access is a separate user-controlled grant for BitChord playback-status/artwork sync and optional ride-end detection. Tablet search and song playback use the authorized Media3 browser connection and do not require Notification access. Ride Companion explains special grants and opens the closest available settings screen. The optional ride-end detector inspects only Uber Driver and Lyft Driver notification text on-device. Android shows an ongoing notification while the bridge is active.
- The phone bridge uses low-power BLE advertising and media-session callbacks instead of polling playback. BitChord catalog searches run only after a rider searches, and a newer search replaces an older request. Passenger-ad images decode off the tablet UI thread and scale near screen resolution; video ads use the tablet's video decoder while visible.
- Now-playing artwork comes from BitChord's media-session metadata or the matching media notification when available. Transport controls use the active BitChord media session. Tablet search and selection require the compatible fork; the official BitChord package is not granted controller access.
- Install and connect both devices to confirm BitChord browsing, song selection, playback and notification artwork with the actual phone, tablet and Android versions.
- Confirm the phone shows “Tablet reset. Ready for the next passenger.” after tapping the reset action; then verify the tablet choices cleared, ad screensaver resumed, and BitChord kept playing through Android Auto.
- Try a comfort request, quiet mode, one quick BitChord pick, local recommendations, TalkBack, and Spanish on the tablet before relying on the app during a ride.
