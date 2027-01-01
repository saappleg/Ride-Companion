# Ride Companion music relay

This Worker provides the internet path for the passenger phone remote. The tablet creates a short-lived room, displays its HTTPS link as a QR code, and keeps an outbound WebSocket open while Ride Companion is in use. The passenger page connects over cellular; encrypted commands and state travel through the relay to the tablet, which forwards supported music actions through the existing paired phone bridge to BitChord.

The relay does not call BitChord, Uber, Lyft, or any music provider. Music and tracking room IDs are mutually exclusive, even when a guest knows the music room path; neither API may repurpose the other’s active room. It forwards encrypted messages only. It does not store search terms, track metadata, artwork, rider names, or playback state.

## Session protocol

- The tablet generates a random 32-byte room ID, a separate random 32-byte owner capability, an AES-256-GCM key, and the expiry timestamp. The room ID is a base64url path segment; the AES key is placed only in the QR URL fragment as `#key=<aes-key>`. The fragment is not sent in the page request.
- The tablet opens `wss://<relay-host>/ws/<roomId>?role=tablet&exp=<unix-seconds>` with `Authorization: Bearer <owner-capability>`. The first connection initializes the room. Reconnects must use the same expiry and owner capability.
- The tablet displays the QR only after its authenticated WebSocket is open and the room is reserved. The rider page checks `GET /status/<roomId>` before connecting: 200 means the tablet is online, 503 means to retry, and 410 ends the link without a reconnect loop.
- The rider scans `https://<relay-host>/r/<roomId>#key=<aes-key>`. The page opens `wss://<relay-host>/ws/<roomId>?role=rider` and exchanges commands and state using JSON AES-GCM envelopes: `{"v":1,"n":"<base64url 12-byte nonce>","c":"<base64url ciphertext and tag>"}`.
- The Worker validates the envelope shape and size, then forwards it unchanged to the other role. It never decrypts or parses music data. The tablet and rider must deduplicate command IDs after decryption.
- `DELETE /revoke/<roomId>` requires the tablet's owner capability in the `Authorization` header. The relay stores only its SHA-256 hash. Revocation closes both sockets; expiry does the same and deletes the owner hash. A revoked room's expiry and revocation timestamp are retained for at most 12 hours before cleanup.
- Legacy rooms allow one tablet socket and one rider socket; reconnecting replaces the previous socket for that role. **Car Jam** is an opt-in mode set by the authenticated tablet when creating a fresh room (`&mode=jam`). A Car Jam room permits up to five rider sockets. Reconnects must keep the original mode; the server rejects a mode downgrade. The Durable Object uses WebSocket Hibernation so idle sessions can sleep without dropping connected clients.
- The Car Jam QR adds `?mode=jam` before the existing fragment. This is a UI hint, not an authorization boundary. The tablet enforces a queue-only guest command allowlist: state, public catalog search, category, collection browse/back, page, and queue. The web UI hides play/pause/skip and refuses to issue these commands. A new tablet is not required for a legacy room.   The tablet checks `/health` for `capabilities: { carJamVersion: 1, carJamMaxGuests: 5 }` (the same response also advertises `bridgeVersion: 1` and `advertisePage: 1`) before opening or reconnecting in Jam mode, and also requires `X-Ride-Companion-Car-Jam: 1` on the actual authenticated WebSocket upgrade. Old Workers return only `{status: "ok"}` and cannot unlock the Car Jam QR. If unavailable, the driver may explicitly disable Car Jam to use the legacy single-guest remote; the app never silently downgrades requests-only permissions. Deploy the updated relay to enable multi-guest mode.
- Car Jam's tablet uses a deliberately **shared ride search**: queries and returned public catalog results are visible to other guests in the same ride, as disclosed next to search. The tablet does not persist browser-originated searches to recent-search history. Guests see only the current track and confirmed request history, not the driver's personal library or actual queue. The tablet limits requests to 25 unique requests per ride; only BitChord-confirmed additions appear as confirmed. A timed-out unknown delivery is not automatically retried or shown as successful.
- Driver setup (PIN protected) → Car Jam: enable browser music, select requests-only Car Jam, and renew the guest link as needed. Disabling browser music, changing either mode, resetting the rider, or renewing revokes the old room and removes its key from memory. The old single-rider remote option remains available for drivers who explicitly prefer playback control. No extra service, account, app or Wi-Fi is needed for guests.

The room has a maximum lifetime of 12 hours; the app chooses a six-hour ride lifetime. The app generates a new room ID and capabilities for the next passenger session.

## Phone-to-tablet internet bridge

- `GET /bridge/<roomId>` (WebSocket upgrade) carries the same JSON payloads the phone and tablet already exchange over Bluetooth. The phone opens `?role=phone` with `Authorization: Bearer <token>` and must connect first; the tablet opens `?role=tablet` with the same token and receives `503` while no phone socket is open. A room accepts one phone and one tablet; a newer connection for the same role replaces the older one (`4001`).
- The phone creates the room credentials (random 32-byte room ID, token, and AES-256-GCM key) and shares them with the tablet once over the paired Bluetooth link inside a `{"kind":"internetBridge",…}` payload. The relay stores only the SHA-256 hash of the token, never the key, and deletes the room after 30 days without the phone reconnecting.
- Clients send AES-256-GCM envelopes `{"v":1,"n":"<nonce>","c":"<ciphertext and tag>"}`; the relay validates size and rate limits and forwards the text frame unchanged. It never decrypts payload data. Frames over 512 KiB or empty frames close the sender (`1009`); non-text frames close with `1003`.
- Plaintext relay control frames start with `{"rc":`: `{"rc":"presence","tablet":true|false}` goes to the phone when the tablet joins or leaves, and `{"rc":"phoneOffline"}` goes to the tablet before the relay closes it (`1013`) when the phone leaves. The tablet also treats that control frame as a lost internet link and falls back to Bluetooth.
- Limits per minute per socket: tablet 400 messages / 2 MiB; phone 900 messages / 8 MiB. With hibernatable WebSockets, the relay forwards frames and keeps no message history, so a reconnecting client requests a fresh snapshot over its own protocol.

## Advertise page

- `GET /advertise` serves `public/advertise.html`: the tablet ad-space page with two Steadlane Stripe Payment Links, **$10 / month — You provide the ad** and **$20 / month — We create the ad**. The page is static apart from the relay's CSP nonce rewrite; payments happen on Stripe and no payment data passes through this Worker.

The room has a maximum lifetime of 12 hours; the app chooses a six-hour ride lifetime. The app generates a new room ID and capabilities for the next passenger session.

## Relay limits and data handling

- Maximum frame size: 128 KiB.
- Rider limit: 120 messages and 768 KiB per minute.
- Tablet limit: 360 messages and 3 MiB per minute.
- No message bodies, room credentials, owner tokens, search strings, track names, or artwork are written to Durable Object storage or logged by this Worker.
- Durable storage is limited to session expiry, music room mode, revocation state and timestamp, the SHA-256 owner-capability hash while active, and per-socket role/rate counters in WebSocket attachments. Ended-room records are removed after the retention window.
- Requests use HTTPS/WSS on the `workers.dev` hostname. The remote page applies a restrictive content security policy, disables referrers and caching, and loads no third-party assets.

Cloudflare's Free plan currently supports SQLite-backed Durable Objects, subject to its daily request, duration, and storage limits. Hibernation reduces idle compute, but usage limits can still affect availability. Check [Workers pricing](https://developers.cloudflare.com/workers/platform/pricing/) and [Durable Objects pricing and limits](https://developers.cloudflare.com/durable-objects/platform/pricing/) before enabling this for regular rides.

## Local development

Requires Node.js and npm. From this directory:

```sh
npm ci
npm run typecheck
npm run dev
```

Wrangler provides local Durable Object and static-asset emulation. In local development, use the WebSocket URL printed by Wrangler and test the rider page on a device that can reach that development host. Room expiry and both WebSocket roles should be exercised before changing the protocol.

The local-only Car Jam smoke fixture exercises the real Worker/Python WebSocket connection and Chromium guest UX using synthetic metadata (no playback or provider calls). Run it against the loopback Wrangler server only:

```bash
python -m pip install -r tests/requirements.txt
python -m playwright install chromium
CAR_JAM_TEST_URL=http://127.0.0.1:8787 python tests/car-jam-smoke.py
```

To exercise the phone-tablet bridge and `/advertise` page against the same loopback server, run the smaller smoke test:

```bash
RELAY_BASE=http://127.0.0.1:8787 python tests/bridge-smoke.py
```

`CAR_JAM_SCREENSHOTS` chooses the screenshot directory. The fixture checks legacy and multi-guest mode, five-guest capacity, directional encrypted forwarding, authenticated mode, host and rider reconnect, revocation, mobile keyboard/search, confirmed requests, and light/dark layouts. The Android CI Worker job runs it locally and captures synthetic screenshots; no deployment credentials are used. The tablet's actual Android/BLE queue callback still needs a paired-device test with a permitted media fixture.

## GitHub deployment

The `Deploy music relay` workflow runs when relay files change on `main`, or when manually dispatched on `main`, only when the repository Actions variable `RIDE_COMPANION_MUSIC_RELAY_DEPLOY_ENABLED` is `true`. It deploys this Worker to the account's `workers.dev` hostname and attempts to set `RIDE_COMPANION_MUSIC_RELAY_URL` to the resulting HTTPS base URL.

Before the first deployment:

1. Enable a `workers.dev` subdomain in the Cloudflare account.
2. Create a Cloudflare API token scoped to that account with **Workers Scripts: Edit** permission. Add it to Ride Companion's GitHub repository as the Actions secret `CLOUDFLARE_API_TOKEN`; add the matching account ID as `CLOUDFLARE_ACCOUNT_ID`. Set the Actions variable `RIDE_COMPANION_MUSIC_RELAY_DEPLOY_ENABLED` to `true` to turn on automatic relay deployments.
3. Allow the workflow's `GITHUB_TOKEN` to use `actions: write`, which it needs to create or update the repository Actions variable. If the GitHub organization or repository policy prevents that write, the workflow prints the public Worker URL and a warning; add or update `RIDE_COMPANION_MUSIC_RELAY_URL` manually under **Settings → Secrets and variables → Actions → Variables**.

The Worker name is `ride-companion-music-relay`. Wrangler prints the deployed `workers.dev` URL at the end of a successful deployment. No custom domain or inbound connection to the car is required.
