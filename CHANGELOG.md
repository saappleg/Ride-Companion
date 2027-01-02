# Changelog

## Version 1.0.0-beta.9

- Updates the passenger screens and the phone console to follow Material 3 and Material 3 Expressive guidance. The evergreen and warm brand palette stays the same, and dynamic color is not used.
- Adds the full Material 3 color role set to the light and dark themes, the official expressive corner radius scale (4, 8, 12, 16, 20, 28, 32, and 48 dp), and all 15 emphasized text styles. Screens use the theme tokens instead of fixed colors, corner radii, and font weights.
- Fixes low-contrast text so it meets WCAG AA: the light Home header gradient, the bottom dock labels, borders, and selected state, the karaoke hint text, and the weather day sky panel.
- Replaces the Hourly and Weekly chips with a single-choice segmented button, uses the Material 3 primary tab row in the tablet jam dialog, moves the karaoke timing slider to the current Material 3 slider API, and uses window size classes for adaptive layouts.
- Removes vertical tint elevation from surfaces that use a custom color, and shows the games featured card text with the correct container color.
- Adds `ThemeContrastTest` unit tests that check the color roles and the feature color tokens against WCAG AA contrast.
- Physical phone and tablet visual check of the Material 3 update remains pending.
- Build 114.

## Version 1.0.0-beta.8

- Redesigns the tablet Home and Info forecast for **Hourly** and **Weekly** modes with a blue sky panel, drawn weather icons, and shorter labels.
- Weekly shows seven day cards with the day name, a weather icon, high and low temperatures, a short condition, and a rain drop with percent when rain is possible. All seven cards fit in one row when space allows; on narrow screens they scroll sideways.
- Hourly shows a compact strip with the time, weather icon, temperature, and a rain drop with percent when rain is possible. All seven hours fit when space allows; otherwise the strip scrolls sideways.
- Renames the Daily chip to **Hourly** and adds short labels and Spanish text for the new forecast cards.
- Physical phone and tablet verification of the new forecast layout remains pending.
- Build 113.

## Version 1.0.0-beta.7

- Switches tablet weather to MET Norway Locationforecast, which is free to use for any purpose, including paid apps and ads, under CC BY 4.0 and needs no API key. Shows current conditions, the next 7 hourly readings, and a 7-day forecast. The tablet Home and Info weather cards keep the **Daily / Weekly** switch: **Daily** shows the next 7 hours and **Weekly** shows the next 7 days. The phone uses its approximate location automatically (with an optional city override in the profile), and city lookup uses Android's built-in geocoder. Automatic updates wait for the provider's cache window (at least 30 minutes, with a 3-hour fallback), **Refresh local weather** checks for new weather after that window, and current conditions expire after 6 hours. The weather card credits **Weather data by MET Norway (CC BY 4.0)**.
- Removes the weather API key field and old `open_meteo_api_key` and `weather_api_key` secrets on upgrade.
- Adds a **Clear effect** button at the top right of each seasonal tablet effect. It hides the greeting, hint, and particles for the rest of that local date.
- Expands the physical-device checklist at `qa/1.0-phone-tablet-acceptance.md` with weather and automatic location, Daily/Weekly forecast, and holiday theme plus **Clear effect** checks.
- Physical phone and tablet verification of these changes remains pending.
- Build 112.

## Version 1.0.0-beta.6

- Defers automatic update install prompts during an active ride and opens the ready update after the next-passenger reset completes. Manual install requests still open immediately.
- Adds a **Ready for a ride?** checklist to the phone Overview tab for the bridge, Nearby devices, request alerts, tablet connection, matching app versions, battery optimization, optional notification access, optional Live Updates, tablet battery, and a ready update.
- Exchanges app version names and build codes between the phone and tablet. A mismatch warns which device needs the update on the phone checklist and the tablet connection health card.
- Sends tablet battery level and charging state to the phone and shows it in **Tablet battery**, with a low-battery warning when the tablet is at 20% or lower and not charging.
- Adds a 5-second Undo window for manual **Next passenger** resets on the phone console and bridge notification. Automatic and Steadlane resets stay immediate.
- Resets the passenger tablet when a Steadlane booking starts or finishes, including a direct change from one booking to another, without resetting twice for the same booking. A reset for an active new booking keeps that new passenger name and re-sends the welcome after the tablet clears.
- Stores Steadlane access/refresh tokens, the share-link write token, the Supabase key, and the optional Open-Meteo customer API key with Android Keystore AES/GCM encryption. Existing plaintext values migrate on first read and are removed after encryption succeeds.
- Adds a 135-question Spanish typed-answer practice bank and enables **Write-in challenge** for Spanish. Spanish practice strips leading articles and diacritics when checking answers and keeps separate progress from English.
- Switches tablet weather to Open-Meteo for current conditions, the next 7 hourly readings, and a 7-day forecast. The tablet Home and Info weather cards have a **Daily / Weekly** switch: **Daily** shows the next 7 hours and **Weekly** shows the next 7 days. The phone uses its approximate location automatically (with an optional city override in the profile), and an Open-Meteo customer API key is optional for commercial use. Automatic updates still run every 20 minutes while the phone bridge is running, and **Refresh local weather** updates immediately.
- Expands seasonal tablet effects with tap interaction: Christmas snowfall and little Christmas trees (Dec 24–25), New Year fireworks with **Happy New Year YYYY** (Dec 31–Jan 2), red, white, and blue Fourth of July fireworks (Jul 4), drifting hearts for Valentine's Day (Feb 14), shamrocks for St. Patrick's Day (Mar 17), green leaves for Earth Day (Apr 22), bats and pumpkins for Halloween (Oct 31), and autumn leaves and pumpkins for Thanksgiving (fourth Thursday of November). Taps anywhere on the passenger display add particles without blocking controls.
- Adds a repeatable physical-device checklist at `qa/1.0-phone-tablet-acceptance.md`. The real phone/tablet acceptance pass is still pending.
- Physical phone and tablet verification of these changes remains pending.
- Build 111.

## Version 1.0.0-beta.5

- Adds a full-screen tablet welcome when the driver enters a new passenger name. It shows **Welcome [name]**, **Hope you enjoy your ride.**, **If you need anything, please ask.**, and **Tap here to continue your experience**. Tap anywhere to go back to the ride screens. It uses the app's matching light and dark palette, flat surfaces, left-aligned text, and a plain underlined tap action. It shows once per name update, stays hidden during next-passenger reset, and has Spanish text.
- Physical phone and tablet verification remains pending.
- Build 110.

## Version 1.0.0-beta.4

- Fixes the tablet music cover and karaoke display refreshing during playback. The phone now sends a player update only when the song, title, artist, play state, or error changes; playback position travels in the smaller karaoke clock update. The tablet also skips redundant UI redraws when the visible player state did not change.
- Keeps karaoke working after the tablet switches between Bluetooth and the internet link. The tablet subscribes again on the active link, and the phone drops unused Bluetooth karaoke subscriptions while the internet link is active.
- Widens the tablet activity log to the newest 24,000 characters and keeps complete lines, so the newest events survive when the log is shared. Noisy repeated lines are collapsed or rate-limited.
- Adds a phone activity log to **Connect → Crash log → Share crash log**. It records bridge commands, player sends, karaoke subscriptions, lyric requests and results, karaoke clock and window sends, internet tablet presence, and next-passenger reset requests and results.
- Adds **Driver setup → Device logs → Share tablet logs** so the tablet crash log and activity log can be shared directly when the phone link is down.
- Adds tablet diagnostics for karaoke windows and clocks that are applied or ignored, link generation changes, and payload details. A tablet bridge payload error is now recorded in the crash log instead of closing the app.
- Physical phone and tablet verification of the refresh fix, karaoke link switch, and new logs remains pending.
- Build 109.

## Version 1.0.0-beta.3

- Adds an **App updates** section to the phone's driver console Overview tab. It shows the update status (checking, downloading, ready, up to date, or failed) and has a **Check for update** / **Install update** button, the same as the tablet's Driver setup. The button is disabled while a check or download runs.
- Adds Spanish text for the phone's new update labels.
- Physical phone verification of the phone console update controls remains pending.
- Build 108.

## Version 1.0.0-beta.2

- Adds automatic update checks when the app opens (at most once an hour) and every 6 hours in the background. New versions still download and verify in the background.
- When a verified update is ready and the main app screen is open, the app now opens the install screen and goes straight to Android's install confirmation. The automatic prompt shows once per version; tapping **Later** stops repeat prompts for that version.
- If Android still needs permission to install unknown apps, the app opens that settings screen once. Returning to the app continues the install.
- Adds an **App updates** section to the tablet's PIN-gated **Driver setup** dialog. It shows the update status (checking, downloading, ready, up to date, or failed) and has a **Check for update** / **Install update** button. A manual request installs as soon as the download finishes and retries on the next check if offline.
- Adds Spanish text for the new update labels.
- Physical phone and tablet verification of the automatic update prompt and the Driver setup update controls remains pending.
- Build 107.

## Version 1.0.0-beta

- Moves to the 1.0 beta name: version 1.0.0-beta, build 106.
- Fixes the missing passenger name entry in the notification. Android removes text-reply buttons from promoted Live Updates, so **Set name** and **Change name** now open a short passenger first name dialog in the app. Save sends the name to the tablet.
- Adds the tablet activity log. The tablet records its background work (Bluetooth and internet link changes, music payloads and sends, artwork clear and load, error messages, karaoke subscriptions, music remote state, reset steps and UI refreshes), collapses repeated lines, and syncs the log to the phone. **Connect → Crash log → Share crash log** now includes a **Tablet activity log (synced to this phone)** section.
- Adds a **Music control QR** to the phone's Connect tab. The phone shows the same Jam QR link as the tablet, so passengers can scan either screen. The QR hides when the tablet's music remote stops or the link expires.
- The in-app updater now accepts version names with a suffix such as `1.0.0-beta`.
- Physical phone and tablet verification of the name dialog, the activity log, and the phone QR remains pending.

## Version 0.5.99

- Fixes the next-passenger reset failing with "Tablet did not reset" or closing the tablet app. The tablet's music remote session now clears its connection pool on a background thread, so the reset no longer hits Android's main-thread network block (`NetworkOnMainThreadException`). The Car Jam capability check is also cancelled on that thread.
- Physical phone and tablet verification of the reset fix remains pending.

## Version 0.5.98

- Adds a second ongoing phone notification, **Tablet connected** or **Tablet not connected**, that shows whether the phone has the tablet link over Bluetooth, the internet, or both. The driver console Overview shows the same **Tablet connection** line. Tapping the notification opens the driver console.
- Syncs the tablet crash log to the phone when the link comes up and after a failed next-passenger reset. The phone's **Connect → Crash log → Share crash log** now shares both phone and tablet reports, and the status line says which reports exist. On Bluetooth only, the newest tablet entry arrives shortened to its first 180 characters; the full log needs the internet link.
- Fixes the next-passenger reset failing with "Tablet did not reset": the tablet no longer rejects a reset as expired by comparing the phone's short command window with its own clock. The tablet records the reset failure in its log, so the phone receives the error text.
- Physical phone and tablet verification of the new notification, the tablet log sync, and the reset fix remains pending.

## Version 0.5.97

- Adds an on-device crash log. Uncaught crashes and guarded bridge or reset failures are saved on the phone, and **Connect → Crash log → Share crash log** opens Android's share sheet with the saved text. Nothing is sent unless the driver shares it.
- Keeps the Android Live Update always on so the passenger name can be set from the ongoing notification at any time.
- Hardens the next-passenger reset: a failed reset no longer stops the tablet app, and the music remote QR bitmap is no longer recycled while the screen can still draw it. The reset still clears passenger data only and keeps the pairing and internet bridge connection.
- Tightens the phone-tablet links: faster internet bridge retries (1 s to 8 s instead of 2 s to 30 s), an immediate reconnect when the tablet app resumes or the phone bridge restarts, Bluetooth advertising restarts after the tablet disconnects with balanced advertising, and faster tablet Bluetooth scans and reconnects.
- Physical phone and tablet verification of the reset fix, the always-on Live Update, and the link changes remains pending.

## Version 0.5.96

- Restyles the bundled Pet Care, Steadlane, DueVinci, and new ad-space tablet ads around one Steadlane-style end card: flat light card, brand row, headline, description, plan rows, website address, and a QR tile on the left in landscape or bottom in portrait. The Pet Care, DueVinci, and ad-space videos were re-rendered at 17 s, 1920x1080, 30 fps; existing selections and explicit clearing stay respected.
- Adds a bundled **Put your business here.** house ad whose QR points at the relay's new `/advertise` page. That page sells monthly tablet ad placement through Steadlane's Stripe account with two subscriptions: **$10 / month — You provide the ad** and **$20 / month — We create the ad**. Stripe handles billing and the charge appears as Steadlane.
- Adds an optional internet bridge for the full phone-tablet feature set. After normal Bluetooth pairing, the phone shares a random room ID, token, and AES-256-GCM key over Bluetooth; both sides then use the relay's `/bridge/<roomId>` WebSocket with the same encrypted JSON bridge payloads. The tablet prefers the internet link, keeps Bluetooth paired, falls back to Bluetooth automatically with a playback refresh when the internet link drops, and reports when only Bluetooth is left to reconnect.
- Adds relay `BridgeRoom` Durable Object plus a v2 SQLite migration, `/bridge` and `/advertise` routes, and updated `/health` capabilities.
- Adds unit tests for the bridge protocol (credential generation, relay URL validation, handshake parsing, AES-GCM envelope round trip and tamper rejection) and a local relay smoke test (`relay/tests/bridge-smoke.py`). Actual paired phone/tablet internet and Bluetooth fallback checks remain pending.

## Version 0.5.95

- Fixes first-tap dismissal of the full-screen Steadlane booking screen by matching the launcher’s immersive system-bar behavior. Guest Wi-Fi uses the same swipe-to-reveal system-bar behavior.
- The first-touch Steadlane close regression and all emulator instrumentation checks pass; physical-device verification remains pending.

## Version 0.5.94

- Adds a rear-tablet Car Jam panel with shared music search, confirmed requests, guest avatars, voting, and artist-based group suggestions. The browser guest experience includes the corresponding social controls; the driver retains playback authority.
- Keeps the Car Jam panel and ride requests available across short phone Bluetooth and relay interruptions. Reuses rider identity and suppresses replay of submitted queue requests; retries transient relay availability checks and bounds encrypted state traffic.
- Extends synthetic Car Jam relay and reconnect regression coverage. Actual paired phone/tablet verification remains pending.

## Version 0.5.92

- Fixes the crash when opening the Steadlane direct-booking screen from **Enjoyed this ride?** and applies the same lifecycle fix to Guest Wi-Fi.
- Closes both passenger screens when starting the next passenger session.

## Version 0.5.91

- Adds optional Car Jam with QR guest joining and up to five browser guests on a compatible relay; older relays safely retain the legacy remote mode.
- Redesigns mobile guest music search, result lists, now-playing and confirmed requests. Guests request songs without installing BitChord; the driver retains transport controls.
- Preserves encrypted, expiring relay sessions, bounds requests, prevents duplicates and isolates music rooms from ride-tracking links.
- Adds automated synthetic relay, browser and capability checks. Physical paired tablet/phone verification remains pending.

## Version 0.5.90

- Automatically pulls the rider's first name (`passenger_name`) from active Steadlane bookings and syncs it with the **Follow your ride** panel to the passenger tablet on every ride.
- Immediately pushes updated Steadlane ride state and rider names over BLE when detected by background polling, and clears the Steadlane-sourced rider name when the ride ends without overwriting manually entered names.

## Version 0.5.89

- Connects the driver's phone directly to Steadlane (`https://steadlane.now/api/config`, `/api/bookings`, `/api/bookings/:id/tracking`) to automatically pull active rides, live location coordinates, and ETAs into the tablet's **Follow your ride** panel.
- Adds **Share this ride for safety** tracking links (`/follow/<id>` + `/share/<id>`) to the Ride Companion Cloudflare relay worker with a live mobile-friendly SVG path page and one-tap **Share this tracking link** button.
- Automatically revokes the safety share link and stops polling when the Steadlane ride completes, ends, or **Next passenger** resets.

## Version 0.5.88

- Adds a **Follow your ride** panel on the passenger Home screen and full-screen Steadlane view during active Steadlane rides, showing the ride path, destination, ETA, elapsed time, and an optional scannable `https://` Steadlane tracking QR code.
- Adds **Steadlane · Follow your ride** start/update/end controls in the phone driver console's Ride tab and automatically clears active ride tracking on **Next passenger** reset.
- Adds **Tipping options** in driver profile settings (**Venmo**, **Cash App**, **Zelle**, **PayPal**, and **Other**), synced over BLE to the tablet **Info** tab with on-device **Show QR** codes and Spanish translations.

## Version 0.5.87

- Updates the passenger Home screen Steadlane tile copy to **Enjoyed this ride?** / **Click here to book with me directly.** with matching Spanish translations.

## Version 0.5.86

- Adds an **Enjoy this ride** tile on the passenger Home screen that opens a full-screen Steadlane direct-booking page with the brand mark, direct-booking info, `steadlane.now`, QR code, and Spanish translations.

## Version 0.5.85

- Automatically loads the three bundled offline business ad videos (Pet Care by Steven, Steadlane, and DueVinci) on fresh tablet installs while keeping existing ad selections and explicit clearing respected.
- Completes Spanish localization for ad QR fallback and accessibility labels.
- Resets karaoke lyric window replay on subscribe, retry, and when the last subscriber disconnects so reopening karaoke during the same lyric line loads lyrics immediately.

## Version 0.5.84

- Replaces the Steadlane marketplace ad with a direct-booking invitation for Steven at `steadlane.now`, retains Uber and Lyft as options, and updates the Steadlane QR card and Spanish copy.
- Shows a clear rider-facing message when a song or queue request cannot reach the phone or BitChord.
- Clarifies music remote status guidance between a disconnected phone, unavailable BitChord, and an unavailable phone remote.
- Hides **More results** while the search box contains an unsubmitted query.
- Refines the passenger game lobby for faster selection.

## Version 0.5.83

- Adds an age confirmation before QR codes appear for the two local Meetmarket and Sniffies ads.
- Removes known earlier Meetmarket and Sniffies designs from selected local ads, including resized posters and older QR videos.
- Keeps the age choice temporary and generates the QR code on the tablet only after confirmation.

## Version 0.5.82

- Redesign Home with a scenic greeting, adaptive shortcuts and larger music picks.
- Give track details more room in the narrow playback panel.
- Add album artwork, layered color and a line progress bar to karaoke.

## Version 0.5.81

- Group private tablet settings into expandable categories with inline ad timing and a Wi-Fi password visibility control.
- Simplify driver settings, show editing hints on focus and offer original music pick defaults.

## Version 0.5.80

- Confirms Play Now requests with a request ID and BitChord's verified Media3 item identity, replacing title-prefix matching that could confirm another recording.
- Retries selection confirmations with the exact playback revision and snapshot until the tablet acknowledges it, so a dropped one-shot response cannot leave the passenger waiting.
- Matches notification artwork only by the active media ID; missing or uncorrelated covers now remain on the safe placeholder instead of reusing a previous song's cover.
- Adds a driver-side lyric timing adjustment from 1.5 seconds earlier to 1.5 seconds later, with a reset-to-default control; the phone sends only the current adjustment alongside karaoke clock updates.
- Rejects stale versioned playback before changing connection state and fences notifications to the active BLE connection generation.
- Separates Now Playing artwork decoding from catalog thumbnails, retries interrupted artwork transfers with bounded refresh, and replays a small active lyric window after packet loss.
- Bounds local karaoke clock prediction, accounts for playback speed, and reduces lyric-only updates while respecting Android's reduced-animation setting.
- Replaces the compact tablet's fixed side rail and media panel with a labeled navigation bar and responsive player; hides nonessential controls while the keyboard is open.
- Redesigns Home around Music, Comfort, Karaoke, Games, configured Wi-Fi, and Rest Mode, with weather and welcome details kept compact.
- Presents Guest Wi-Fi in a full-screen, responsive card with a large QR code and password reveal/hide control.
- Keeps Pause Ads, Quiet Ride preferences, and Rest Mode as separate passenger choices.
- Adds debug-only passenger and driver showcase screens, emulator regression checks, responsive screenshots, and cloud-built APK candidates for both existing signing certificates without publishing a release.
- Preserves the current stable dependency set after checking official release information; no dependency upgrade was needed.

## Version 0.5.79

- Adapts the passenger Home shortcuts to medium tablet widths and larger text, with ride comfort actions easier to find.
- Keeps karaoke active across theme changes, prevents idle-ad interruptions during singing, and updates lyrics without refreshing the full launcher.
- Wraps long synchronized lyrics and improves the intro and instrumental-break status.
- Updates Gradle, the Android Gradle Plugin, Core, Media3, TypeScript, and Cloudflare Worker types to current stable releases.
- Targets Android 16 (API 36) while compiling against API 37.2; keeps the runtime target on the current stable Android release.


## Version 0.5.78

- Declares camera hardware optional so camera-less tablets remain installable while devices with cameras keep QR scanning support.

## Version 0.5.77

- Keeps passenger-game fullscreen APIs scoped to supported Android versions, preserving the older-device fallback.

## Version 0.5.76

- Keeps Android 11+ immersive system-bar APIs guarded for older Android devices while making the release lint gate pass cleanly.

## Version 0.5.75

- Keeps Android 17 QPR2 backdrop blur isolated behind the supported API check, with the readable fallback for older Android versions.

## Version 0.5.74

- Rounds character highlighting at word and syllable midpoint boundaries so timed lyric progression matches the expected partial-word position.

## Version 0.5.73

- Runs the timed-lyrics parser unit tests against the real JSON implementation on the JVM, so lyric payload parsing is exercised by the release gate.

## Version 0.5.72

- Keeps tablet playback controls available whenever BitChord playback is ready, even when a song has no synced lyrics.
- Shows a setup hint for enabling synced lyrics in BitChord on the OnePlus 13 and uses “Lyrics start soon” for song intros instead of “Instrumental break.”
- Raises the contrast of nearby lyric lines for easier reading in both light and dark modes.

## Version 0.5.71

- Sends compact, revision-numbered now-playing updates before separately transferring album art. Drops superseded artwork, ignores delayed covers for older tracks, and requests a fresh playback snapshot when the tablet reconnects.
- Keeps media commands and status aligned to the active BitChord player and avoids falling back to an older Android media session when the Media3 item is current.
- Improves the passenger home, compact controls, music search, reset recovery, comfort request feedback, driver setup and display-default handling.
- Adds a tablet karaoke screen that uses BitChord's timed lyrics, with syllable-aware word highlighting and a playhead kept in step with the OnePlus 13. Playback audio stays on the phone and continues through Android Auto.
- Tags lyric updates to the current track, clears stale lines on skip and reconnect, and sends only the visible lyric window over Bluetooth Low Energy.
- Adds regression coverage for rapid track changes, delayed art, reconnects, repeated song titles, lyric parsing and word timing.

## Version 0.5.69

- Rebuilds the right-side media panel as a compact frosted card instead of a full-height strip. Album art and track details sit together above familiar previous, play/pause, and next controls; the phone remote QR and display controls stay available below.
- Raises now-playing artwork to a bounded 320-pixel source and caps each compressed JPEG at 18 KB before Bluetooth transport; the tablet no longer downsamples it to the smaller search-thumbnail size.
- Replaces build-configuration errors in the passenger-facing phone-remote status with a short message and tablet fallback in English and Spanish.

## Version 0.5.68

- Adds a cellular music remote QR to the tablet side panel. Riders use their own phone data to search BitChord songs, artists, albums, and playlists, browse collections, choose play-now or queue, and control previous/play-pause/next.
- Encrypts remote music state and commands on the devices with AES-GCM. The Cloudflare relay routes opaque frames; each passenger reset revokes the previous room and rotates the QR key, and rooms expire after six hours.
- Adds album-art thumbnails and clear connection/loading/search states to the phone remote. It exposes music controls only; driver settings and passenger identity remain on the tablet/driver app.
- Expands the side media panel with larger album art and transport buttons, followed by the phone-control QR and separate display controls.
- Gives Pet Care, Steadlane, and DueVinci distinct brand-specific QR end cards. Steadlane now explains that riders can request a preferred driver and see the assigned driver's photo, name, and vehicle before pickup; requests depend on availability.
- Replaces the three bundled videos with separate brand-led sequences based on each site's actual look and content: Pet Care's in-home services and Meet & Greet, DueVinci's study planner, and Steadlane's preferred-driver request and accepted-driver details.
- Shows the music QR only after the tablet has reserved its secure relay session, bounds artwork in remote state frames, stops reconnecting expired links, and removes ended-room metadata after its retention window.

## Version 0.5.67

- Removes the full-width bottom media dock and places persistent music playback plus display controls beside the passenger navigation rail.
- Adds a visible **Driver settings** lock and a direct **Connect phone** shortcut on the rail; pairing and setup still require the driver's PIN.
- Repositions the expanded playback popup for the new side-panel layout.

## Version 0.5.66

- Makes passenger reset recovery idempotent across process interruption. Repeated commands resume browser-data cleanup without resetting later rider data; overlapping cleanup is serialized and recent completed command IDs are remembered. Success is acknowledged only after each command's cleanup finishes.

## Version 0.5.65

- Moves passenger section navigation to a compact icon-only left rail with Bluetooth status and time above the sections. A bottom grid button opens the driver-enabled website mini-apps; the dock keeps media and display controls.
- Keeps YouTube inside an allowlisted WebView and adds The Weather Channel as an optional site. Weather requests approximate location only after disclosure and only when opened. Both views block navigation outside their approved HTTPS hosts; closing or resetting clears browsing data and returns to Home.
- Adds optional guest Wi-Fi sharing from Home and Comfort. Driver-entered credentials are encrypted with Android Keystore, and Ride Companion creates the join QR on-device without reading Android's saved Wi-Fi networks.
- Lets a rider choose **Play song now** or **Add to queue** for a playable search result. Queue requests use BitChord's authorized Ride Companion command and return a confirmation or timeout message.
- Adds standard Media3 Next and Previous fallbacks when the stricter adjacent-media-item commands are unavailable.

## Version 0.5.64

- Makes scored trivia use authored choices and adds a write-in challenge for the offline English workbook, so broad answer data is not turned into misleading multiple-choice options.
- Adds more sourced reasoning questions and improves question balance, answer explanations, and repeat handling across mixed and topic rounds.
- Adds first-letter help, skip, and first-try scoring to Word Scramble; improves Memory Match variety and spoken feedback; simplifies the game lobby.
- Restyles the bottom dock to follow the supplied Android Auto reference: a black control strip, app-grid launcher, direct section tabs, album art, and compact playback controls.
- Reworks Pet Care, Steadlane, and DueVinci as distinct brand-led ad rolls, with accurate calls to action and scannable QR cards.
- Removes WhiskerField from the bundled ad rotation and clears its old saved entries while preserving rider-selected media and the Hytch-to-Steadlane migration.

## Version 0.5.63

- Refines the passenger tablet with a CIELO-inspired adaptive Material 3 Expressive layout, keeping Ride Companion's evergreen and warm-neutral palette, Android Auto-style dock actions, and large-text readability.
- Uses full-width game choices and consistent trivia topic colors, and removes the duplicate phone **Next passenger** action while retaining the pinned reset.
- Hardens passenger reset delivery across Bluetooth reconnects and timeouts so an old command cannot reset a later rider, and makes failed links recoverable with an explicit retry.
- Improves BitChord playback and artwork state updates, retries transient now-playing art failures with capped backoff, and reports bridge delivery status only when the available transport confirms it.
- Keeps an ad campaign destination visible when a QR code cannot fit legibly at the current display and text size.

## Version 0.5.62

- Requests Android Live Update promotion while a driver-entered passenger name marks the active ride, and ends the request after **Next passenger** is confirmed by the tablet.
- Adds a Live Updates status and settings link in the phone's Connect tab, with the normal ongoing bridge notification retained when promotion is unavailable or disabled.

## Version 0.5.61

- Removes Uber/Lyft passenger-name screen reading and its Accessibility settings flow. Passenger names now come only from the driver's text entry in the ongoing phone notification.
- Keeps the current-name display, Bluetooth sync, and tablet-confirmed **Next passenger** reset.

## Version 0.5.60

- Adds inline passenger first-name entry to the phone's ongoing bridge notification, so the driver can set or change the tablet greeting without opening Ride Companion.
- Keeps the manual name authoritative over optional Uber/Lyft screen reading until the tablet confirms **Next passenger**; the name remains saved on the phone and syncs when the tablet reconnects.
- Retains the existing first-name-only greeting and clears the name after the tablet confirms reset.

## Version 0.5.59

- Adds an optional, explicitly enabled rider-name welcome. A phone accessibility service checks visible Uber Driver and Lyft Driver text for a clearly labeled rider/passenger name, keeps only the first name, and sends it over the existing paired Bluetooth link. It does not save screenshots or surrounding screen text.
- Shows `Welcome [name]` on the tablet when a name is exposed; otherwise it shows the generic `Welcome` greeting and the requested ride message.
- Adds the current passenger name and a Next passenger reset action to the phone overview and bridge notification. The phone clears the name only after the tablet confirms its reset.
- Opens Android Accessibility settings from the phone console after an in-app disclosure. Uber/Lyft label matching still requires a real-device check; unmatched screens keep the generic greeting.

## Version 0.5.58

- Delivers BitChord search cover-art updates to the tablet instead of replaying the previous catalog snapshot.
- Sends play, pause, and skip commands through BitChord's connected Media3 controller first, keeping the legacy media-session route as a fallback.

## Version 0.5.57

- Shows BitChord results immediately, then loads covers from bounded, HTTPS-only image sources and reuses recent artwork while the bridge is running.
- Preserves album, artist, and playlist result types so the tablet's category filters show the right results.
- Waits for BitChord's normal search response before requesting a result page, avoids scanning its deliberately restricted passenger library, and retries search sooner after a failure.
- Shows WeatherAPI attribution and its safety note wherever Home displays weather, announces comfort updates to screen readers, and removes the extra tint over supported frosted blur.
- Stacks trivia topics and four large answer choices vertically for easier reading and tapping.

## Version 0.5.56

- Replaces the tablet's MySpoti integration with a side-by-side BitChord build made for Ride Companion; the official BitChord installation stays separate.
- Adds native Media3 browse/search and selected-track playback through BitChord's media library service, with package-scoped access for Ride Companion and retained Android Auto/system controllers.
- Improves rider search with keyboard submission, newer-query replacement while a previous search is loading, an explicit retry after search errors, and visible accessible playback-start feedback.
- Makes Notification access optional for tablet search and song playback; it remains available for richer now-playing/artwork sync and optional ride-end reset.
- Updates current music setup instructions and labels to BitChord while preserving prior release history.

## Version 0.5.55

- Sets explicit light and night colors, focus outlines, and cursor colors for driver and rider input fields.
- Improves muted text and disabled media/search controls so unavailable states remain readable.
- Matches the score-entry dialog and ad screen system bars to night mode and applies passenger text scaling to ad details.
- Adds a Steadline offline ad with a verified `steadlane.now` QR destination; bundled Hytch selections migrate to Steadline without clearing other saved ads.
- Keeps campaign copy readable at larger text sizes and states that a passenger account is required to request a ride.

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
