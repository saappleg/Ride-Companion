# Ride Companion music relay

This Worker provides the internet path for the passenger phone remote. The tablet creates a short-lived room, displays its HTTPS link as a QR code, and keeps an outbound WebSocket open while Ride Companion is in use. The passenger page connects over cellular; encrypted commands and state travel through the relay to the tablet, which forwards supported music actions through the existing paired phone bridge to BitChord.

The relay does not call BitChord, Uber, Lyft, or any music provider. It forwards encrypted messages only. It does not store search terms, track metadata, artwork, rider names, or playback state.

## Session protocol

- The tablet generates a random 32-byte room ID, a separate random 32-byte owner capability, an AES-256-GCM key, and the expiry timestamp. The room ID is a base64url path segment; the AES key is placed only in the QR URL fragment as `#key=<aes-key>`. The fragment is not sent in the page request.
- The tablet opens `wss://<relay-host>/ws/<roomId>?role=tablet&exp=<unix-seconds>` with `Authorization: Bearer <owner-capability>`. The first connection initializes the room. Reconnects must use the same expiry and owner capability.
- The tablet displays the QR only after its authenticated WebSocket is open and the room is reserved. The rider page checks `GET /status/<roomId>` before connecting: 200 means the tablet is online, 503 means to retry, and 410 ends the link without a reconnect loop.
- The rider scans `https://<relay-host>/r/<roomId>#key=<aes-key>`. The page opens `wss://<relay-host>/ws/<roomId>?role=rider` and exchanges commands and state using JSON AES-GCM envelopes: `{"v":1,"n":"<base64url 12-byte nonce>","c":"<base64url ciphertext and tag>"}`.
- The Worker validates the envelope shape and size, then forwards it unchanged to the other role. It never decrypts or parses music data. The tablet and rider must deduplicate command IDs after decryption.
- `DELETE /revoke/<roomId>` requires the tablet's owner capability in the `Authorization` header. The relay stores only its SHA-256 hash. Revocation closes both sockets; expiry does the same and deletes the owner hash. A revoked room's expiry and revocation timestamp are retained for at most 12 hours before cleanup.
- One tablet socket and one rider socket are allowed per room. Reconnecting replaces the previous socket for that role. The Durable Object uses WebSocket Hibernation so idle sessions can sleep without dropping connected clients.

The room has a maximum lifetime of 12 hours; the app chooses a six-hour ride lifetime. The app generates a new room ID and capabilities for the next passenger session.

## Relay limits and data handling

- Maximum frame size: 128 KiB.
- Rider limit: 120 messages and 768 KiB per minute.
- Tablet limit: 360 messages and 3 MiB per minute.
- No message bodies, room credentials, owner tokens, search strings, track names, or artwork are written to Durable Object storage or logged by this Worker.
- Durable storage is limited to session expiry, revocation state and timestamp, the SHA-256 owner-capability hash while active, and per-socket role/rate counters in WebSocket attachments. Ended-room records are removed after the retention window.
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

## GitHub deployment

The `Deploy music relay` workflow runs when relay files change on `main`, or when manually dispatched on `main`, only when the repository Actions variable `RIDE_COMPANION_MUSIC_RELAY_DEPLOY_ENABLED` is `true`. It deploys this Worker to the account's `workers.dev` hostname and attempts to set `RIDE_COMPANION_MUSIC_RELAY_URL` to the resulting HTTPS base URL.

Before the first deployment:

1. Enable a `workers.dev` subdomain in the Cloudflare account.
2. Create a Cloudflare API token scoped to that account with **Workers Scripts: Edit** permission. Add it to Ride Companion's GitHub repository as the Actions secret `CLOUDFLARE_API_TOKEN`; add the matching account ID as `CLOUDFLARE_ACCOUNT_ID`. Set the Actions variable `RIDE_COMPANION_MUSIC_RELAY_DEPLOY_ENABLED` to `true` to turn on automatic relay deployments.
3. Allow the workflow's `GITHUB_TOKEN` to use `actions: write`, which it needs to create or update the repository Actions variable. If the GitHub organization or repository policy prevents that write, the workflow prints the public Worker URL and a warning; add or update `RIDE_COMPANION_MUSIC_RELAY_URL` manually under **Settings → Secrets and variables → Actions → Variables**.

The Worker name is `ride-companion-music-relay`. Wrangler prints the deployed `workers.dev` URL at the end of a successful deployment. No custom domain or inbound connection to the car is required.
