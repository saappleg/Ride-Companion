import { DurableObject } from "cloudflare:workers";

export interface Env {
    ROOMS: DurableObjectNamespace;
    BRIDGES: DurableObjectNamespace;
    ASSETS: Fetcher;
}

type Role = "tablet" | "rider";
type RoomMode = "legacy" | "jam";

interface SocketAttachment {
    mode?: RoomMode;
    role: Role;
    windowStartedAt: number;
    messageCount: number;
    byteCount: number;
}

type AuthorizationResult =
    | { ok: true; expiresAt: number; created: boolean; mode: RoomMode }
    | { ok: false; status: 400 | 401 | 404 | 409 | 410; message: string };

const EXPIRY_KEY = "expiresAt";
const REVOKED_KEY = "revoked";
const REVOKED_AT_KEY = "revokedAt";
const OWNER_HASH_KEY = "ownerCapabilityHash";
const ROOM_MODE_KEY = "musicRoomMode";
const SHARE_DATA_KEY = "shareData";
const SHARE_OWNER_KEY = "shareOwnerHash";
const SHARE_EXPIRY_KEY = "shareExpiresAt";
const SHARE_TTL_MS = 6 * 60 * 60 * 1000;
export const MAX_JAM_GUESTS = 5;
export const CAR_JAM_CAPABILITY_VERSION = 1;
export const CAR_JAM_UPGRADE_HEADER = "X-Ride-Companion-Car-Jam";
const MIN_SESSION_TTL_MS = 5 * 60 * 1000;
const MAX_SESSION_TTL_MS = 12 * 60 * 60 * 1000;
const TOMBSTONE_RETENTION_MS = 12 * 60 * 60 * 1000;
const MAX_FRAME_BYTES = 128 * 1024;
const RATE_WINDOW_MS = 60 * 1000;
const RIDER_MAX_MESSAGES_PER_WINDOW = 120;
const TABLET_MAX_MESSAGES_PER_WINDOW = 360;
const RIDER_MAX_BYTES_PER_WINDOW = 768 * 1024;
const TABLET_MAX_BYTES_PER_WINDOW = 3 * 1024 * 1024;

/**
 * A temporary relay room. It stores only session expiry/revocation, the owner
 * capability hash, and per-socket rate-limit attachments. Music payloads are
 * validated as encrypted envelopes and forwarded without being persisted.
 */
export class RemoteRoom extends DurableObject<Env> {
    async fetch(request: Request): Promise<Response> {
        const url = new URL(request.url);
        const pathParts = url.pathname.split("/").filter(Boolean);
        const roomId = pathParts[1];
        if (pathParts.length !== 2 || !isRoomId(roomId)) return response(404, "Not found.");

        if (pathParts[0] === "share") {
            return this.handleShare(request);
        }
        if (pathParts[0] === "revoke") {
            if (request.method !== "DELETE") return methodNotAllowed("DELETE");
            return this.revoke(request);
        }
        if (pathParts[0] === "status") {
            if (request.method !== "GET") return methodNotAllowed("GET");
            return this.roomStatus();
        }
        if (pathParts[0] !== "ws") return response(404, "Not found.");
        if (request.method !== "GET") return methodNotAllowed("GET");
        if (request.headers.get("Upgrade")?.toLowerCase() !== "websocket") {
            return response(426, "WebSocket upgrade required.", { Upgrade: "websocket" });
        }

        const role = url.searchParams.get("role");
        if (role !== "tablet" && role !== "rider") return response(400, "Invalid connection role.");

        const ownerCapability = role === "tablet" ? readBearer(request) : null;
        if (role === "tablet" && !ownerCapability) return response(401, "Tablet authorization required.");
        if (role === "rider" && request.headers.has("Authorization")) {
            return response(400, "Unexpected authorization header.");
        }

        const expirySeconds = role === "tablet" ? parseExpiry(url.searchParams.get("exp")) : null;
        if (role === "tablet" && expirySeconds == null) return response(400, "A valid session expiry is required.");

        const requestedMode = url.searchParams.get("mode");
        if (role === "tablet" && requestedMode !== null && requestedMode !== "jam") {
            return response(400, "Invalid room mode.");
        }
        const authorization = await this.authorizeConnection(role, ownerCapability, expirySeconds, requestedMode === "jam" ? "jam" : "legacy");
        if (!authorization.ok) {
            if (authorization.status === 410) await this.expireRoom();
            return response(authorization.status, authorization.message);
        }

        if (authorization.created) await this.ctx.storage.setAlarm(authorization.expiresAt);

        const sockets = this.ctx.getWebSockets();
        if (role === "rider" && !sockets.some((socket) =>
            attachmentRole(socket) === "tablet" && socket.readyState === WebSocket.OPEN
        )) {
            return response(503, "Tablet is not connected.");
        }

        // Only authenticated tablet creation can opt in. Old rooms keep one-rider semantics.
        if (role === "rider" && authorization.mode === "jam") {
            const activeRiders = sockets.filter((socket) => attachmentRole(socket) === "rider" && socket.readyState === WebSocket.OPEN);
            if (activeRiders.length >= MAX_JAM_GUESTS) return response(429, "This Car Jam is full.");
        } else {
            for (const socket of sockets) {
                if (attachmentRole(socket) === role) closeSocket(socket, 4001, "Replaced by a newer connection.");
            }
        }

        const pair = new WebSocketPair();
        const client = pair[0];
        const server = pair[1];
        const now = Date.now();
        const attachment: SocketAttachment = {
            mode: authorization.mode,
            role,
            windowStartedAt: now,
            messageCount: 0,
            byteCount: 0,
        };
        server.serializeAttachment(attachment);
        this.ctx.acceptWebSocket(server);
        if (role === "tablet") this.hostRevision++;
        return new Response(null, {
            status: 101,
            webSocket: client,
            // Mode must be explicitly acknowledged on the actual upgraded room;
            // a stale health response or rolled-back Worker is not sufficient.
            headers: role === "tablet" && authorization.mode === "jam"
                ? { [CAR_JAM_UPGRADE_HEADER]: String(CAR_JAM_CAPABILITY_VERSION) }
                : undefined,
        });
    }

    async webSocketMessage(socket: WebSocket, message: string | ArrayBuffer): Promise<void> {
        const attachment = socket.deserializeAttachment() as SocketAttachment | null;
        if (!attachment || (attachment.role !== "tablet" && attachment.role !== "rider")) {
            closeSocket(socket, 1008, "Invalid connection state.");
            return;
        }

        if (!(await this.sessionIsActive())) {
            await this.expireRoom();
            closeSocket(socket, 4003, "Ride session ended.");
            return;
        }

        const messageBytes = typeof message === "string"
            ? new TextEncoder().encode(message)
            : new Uint8Array(message);
        if (messageBytes.byteLength === 0 || messageBytes.byteLength > MAX_FRAME_BYTES) {
            closeSocket(socket, 1009, "Message is too large.");
            return;
        }

        if (!this.withinRateLimit(socket, attachment, messageBytes.byteLength)) {
            closeSocket(socket, 1008, "Too many messages.");
            return;
        }

        let envelopeText: string;
        try {
            envelopeText = typeof message === "string"
                ? message
                : new TextDecoder("utf-8", { fatal: true, ignoreBOM: false }).decode(messageBytes);
        } catch {
            closeSocket(socket, 1008, "Invalid encrypted message.");
            return;
        }

        if (!isEncryptedEnvelope(envelopeText)) {
            closeSocket(socket, 1008, "Invalid encrypted message.");
            return;
        }

        const targetRole: Role = attachment.role === "tablet" ? "rider" : "tablet";
        const targets = this.ctx.getWebSockets().filter((candidate) =>
            attachmentRole(candidate) === targetRole && candidate.readyState === WebSocket.OPEN
        );
        if (targets.length === 0) {
            if (attachment.role === "tablet") return;
            closeSocket(socket, 1013, "Tablet is disconnected.");
            return;
        }

        // The plaintext is never decoded here; this room relays only the
        // authenticated AES-GCM envelope between the tablet and rider.
        for (const target of targets) {
            try { target.send(envelopeText); } catch { closeSocket(target, 1011, "Connection error."); }
        }
    }

    // A brief network change must not evict every passenger. Keep only the
    // original rider sockets and never buffer commands while the tablet is away.
    private hostRevision = 0;

    private tabletGone(socket: WebSocket, mode?: RoomMode): void {
        const connected = () => this.ctx.getWebSockets().some(peer =>
            peer !== socket && attachmentRole(peer) === "tablet" && peer.readyState === WebSocket.OPEN);
        if (connected()) return;
        const revision = ++this.hostRevision;
        const riders = this.ctx.getWebSockets().filter(peer => attachmentRole(peer) === "rider");
        if (!riders.length) return;
        const finish = () => {
            if (revision !== this.hostRevision || connected()) return;
            for (const peer of riders) closeSocket(peer, 1013, "Tablet disconnected.");
        };
        if (mode !== "jam") return finish();
        this.ctx.waitUntil(new Promise<void>(resolve => setTimeout(resolve, 20000)).then(finish));
    }

    async webSocketClose(
        socket: WebSocket,
        code: number,
        reason: string,
        _wasClean: boolean,
    ): Promise<void> {
        const attachment = socket.deserializeAttachment() as SocketAttachment | null;
        if (attachment?.role === "tablet") this.tabletGone(socket, attachment.mode);
        if (isValidCloseCode(code)) closeSocket(socket, code, reason.slice(0, 120));
        else closeSocket(socket, 1000, "Connection closed.");
    }

    async webSocketError(socket: WebSocket): Promise<void> {
        const attachment = socket.deserializeAttachment() as SocketAttachment | null;
        closeSocket(socket, 1011, "Connection error.");
        if (attachment?.role === "tablet") this.tabletGone(socket, attachment.mode);
    }

    async alarm(): Promise<void> {
        await this.expireRoom();
    }

    private async authorizeConnection(
        role: Role,
        ownerCapability: string | null,
        expirySeconds: number | null,
        requestedMode: RoomMode,
    ): Promise<AuthorizationResult> {
        const ownerHash = ownerCapability ? await sha256Hex(ownerCapability) : null;
        const now = Date.now();

        return this.ctx.storage.transaction(async (transaction) => {
            const revoked = (await transaction.get<boolean>(REVOKED_KEY)) ?? false;
            const expiresAt = await transaction.get<number>(EXPIRY_KEY);
            const savedOwnerHash = await transaction.get<string>(OWNER_HASH_KEY);
            const mode = (await transaction.get<RoomMode>(ROOM_MODE_KEY)) === "jam" ? "jam" : "legacy";
            // The public URL paths share the same Durable Object ID. A known
            // music invitation must never become a writable tracking room.
            // Check and claim the purpose within the same storage transaction.
            if ((await transaction.get(SHARE_OWNER_KEY)) !== undefined ||
                (await transaction.get(SHARE_DATA_KEY)) !== undefined ||
                (await transaction.get(SHARE_EXPIRY_KEY)) !== undefined) {
                return { ok: false, status: 409, message: "Room ID is reserved for ride tracking." };
            }

            if (revoked) return { ok: false, status: 410, message: "Ride session has ended." };
            if (expiresAt !== undefined && expiresAt <= now) {
                await transaction.put(REVOKED_KEY, true);
                await transaction.put(REVOKED_AT_KEY, now);
                await transaction.delete(OWNER_HASH_KEY);
                return { ok: false, status: 410, message: "Ride session has expired." };
            }

            if (expiresAt === undefined && savedOwnerHash === undefined) {
                if (role !== "tablet" || !ownerHash || expirySeconds == null) {
                    return { ok: false, status: 404, message: "Ride session is not active." };
                }
                const requestedExpiry = expirySeconds * 1000;
                if (requestedExpiry < now + MIN_SESSION_TTL_MS || requestedExpiry > now + MAX_SESSION_TTL_MS) {
                    return { ok: false, status: 400, message: "Session expiry is outside the allowed range." };
                }
                await transaction.put(EXPIRY_KEY, requestedExpiry);
                await transaction.put(OWNER_HASH_KEY, ownerHash);
                await transaction.put(ROOM_MODE_KEY, requestedMode);
                await transaction.put(REVOKED_KEY, false);
                await transaction.delete(REVOKED_AT_KEY);
                return { ok: true, expiresAt: requestedExpiry, created: true, mode: requestedMode };
            }

            if (expiresAt === undefined || !savedOwnerHash) {
                await transaction.put(REVOKED_KEY, true);
                await transaction.put(REVOKED_AT_KEY, now);
                await transaction.delete(OWNER_HASH_KEY);
                return { ok: false, status: 410, message: "Ride session is unavailable." };
            }

            if (role === "tablet") {
                if (!ownerHash || !constantTimeEqual(ownerHash, savedOwnerHash)) {
                    return { ok: false, status: 401, message: "Tablet authorization failed." };
                }
                if (requestedMode !== mode) return { ok: false, status: 401, message: "Tablet session mode does not match." };
                if (expirySeconds !== Math.floor(expiresAt / 1000)) {
                    return { ok: false, status: 401, message: "Tablet session expiry does not match." };
                }
            }

            return { ok: true, expiresAt, created: false, mode };
        });
    }

    private async revoke(request: Request): Promise<Response> {
        const ownerCapability = readBearer(request);
        if (!ownerCapability) return response(401, "Tablet authorization required.");
        const ownerHash = await sha256Hex(ownerCapability);
        const now = Date.now();

        const result = await this.ctx.storage.transaction(async (transaction) => {
            const expiresAt = await transaction.get<number>(EXPIRY_KEY);
            const revoked = (await transaction.get<boolean>(REVOKED_KEY)) ?? false;
            const savedOwnerHash = await transaction.get<string>(OWNER_HASH_KEY);

            if (expiresAt === undefined && savedOwnerHash === undefined) {
                return { status: 404 as const };
            }
            if (expiresAt === undefined) return { status: 404 as const };
            if (savedOwnerHash && !constantTimeEqual(ownerHash, savedOwnerHash)) return { status: 401 as const };
            if (!savedOwnerHash && !revoked) return { status: 401 as const };

            if (revoked || expiresAt <= now) {
                await transaction.put(REVOKED_KEY, true);
                if ((await transaction.get<number>(REVOKED_AT_KEY)) === undefined) {
                    await transaction.put(REVOKED_AT_KEY, now);
                }
                await transaction.delete(OWNER_HASH_KEY);
                return { status: 204 as const };
            }

            await transaction.put(REVOKED_KEY, true);
            await transaction.put(REVOKED_AT_KEY, now);
            await transaction.delete(OWNER_HASH_KEY);
            return { status: 204 as const };
        });

        if (result.status === 204) {
            const revokedAt = await this.ctx.storage.get<number>(REVOKED_AT_KEY);
            if (revokedAt !== undefined) {
                await this.ctx.storage.setAlarm(revokedAt + TOMBSTONE_RETENTION_MS);
            }
            await this.closeAllSockets(4003, "Ride session ended.");
            return new Response(null, { status: 204, headers: { "Cache-Control": "no-store" } });
        }
        if (result.status === 404) return response(404, "Ride session is not active.");
        return response(401, "Tablet authorization failed.");
    }

    private withinRateLimit(socket: WebSocket, attachment: SocketAttachment, messageBytes: number): boolean {
        const now = Date.now();
        if (now - attachment.windowStartedAt >= RATE_WINDOW_MS) {
            attachment.windowStartedAt = now;
            attachment.messageCount = 0;
            attachment.byteCount = 0;
        }

        attachment.messageCount += 1;
        attachment.byteCount += messageBytes;
        const maxMessages = attachment.role === "rider"
            ? RIDER_MAX_MESSAGES_PER_WINDOW
            : TABLET_MAX_MESSAGES_PER_WINDOW;
        const maxBytes = attachment.role === "rider"
            ? RIDER_MAX_BYTES_PER_WINDOW
            : TABLET_MAX_BYTES_PER_WINDOW;
        const allowed = attachment.messageCount <= maxMessages && attachment.byteCount <= maxBytes;
        if (allowed) socket.serializeAttachment(attachment);
        return allowed;
    }

    private async sessionIsActive(): Promise<boolean> {
        const [expiresAt, revoked] = await Promise.all([
            this.ctx.storage.get<number>(EXPIRY_KEY),
            this.ctx.storage.get<boolean>(REVOKED_KEY),
        ]);
        return expiresAt !== undefined && expiresAt > Date.now() && revoked !== true;
    }

    private async roomStatus(): Promise<Response> {
        const [expiresAt, revoked] = await Promise.all([
            this.ctx.storage.get<number>(EXPIRY_KEY),
            this.ctx.storage.get<boolean>(REVOKED_KEY),
        ]);
        if (revoked === true) {
            await this.expireRoom();
            return response(410, "Ride session has ended.");
        }
        if (expiresAt === undefined) return response(410, "Ride session is not active.");
        if (expiresAt <= Date.now()) {
            await this.expireRoom();
            return response(410, "Ride session has expired.");
        }

        const tabletConnected = this.ctx.getWebSockets().some((socket) =>
            attachmentRole(socket) === "tablet" && socket.readyState === WebSocket.OPEN
        );
        if (!tabletConnected) return response(503, "The tablet is reconnecting.");
        if ((await this.ctx.storage.get<RoomMode>(ROOM_MODE_KEY)) === "jam" &&
            this.ctx.getWebSockets().filter((socket) => attachmentRole(socket) === "rider" && socket.readyState === WebSocket.OPEN).length >= MAX_JAM_GUESTS) {
            return response(429, "This Car Jam is full.");
        }
        return response(200, "Ride session is active.");
    }

    private async expireRoom(): Promise<void> {
        const now = Date.now();
        const [expiresAt, revoked, savedRevokedAt] = await Promise.all([
            this.ctx.storage.get<number>(EXPIRY_KEY),
            this.ctx.storage.get<boolean>(REVOKED_KEY),
            this.ctx.storage.get<number>(REVOKED_AT_KEY),
        ]);

        if (revoked === true) {
            const revokedAt = savedRevokedAt ?? now;
            if (savedRevokedAt === undefined) await this.ctx.storage.put(REVOKED_AT_KEY, revokedAt);
            await this.ctx.storage.delete(OWNER_HASH_KEY);
            if (now >= revokedAt + TOMBSTONE_RETENTION_MS) {
                await this.ctx.storage.delete(EXPIRY_KEY);
                await this.ctx.storage.delete(ROOM_MODE_KEY);
                await this.ctx.storage.delete(REVOKED_KEY);
                await this.ctx.storage.delete(REVOKED_AT_KEY);
                await this.ctx.storage.delete(OWNER_HASH_KEY);
                await this.ctx.storage.deleteAlarm();
            } else {
                await this.ctx.storage.setAlarm(revokedAt + TOMBSTONE_RETENTION_MS);
            }
        } else if (expiresAt !== undefined && expiresAt <= now) {
            await this.ctx.storage.put(REVOKED_KEY, true);
            await this.ctx.storage.put(REVOKED_AT_KEY, now);
            await this.ctx.storage.delete(OWNER_HASH_KEY);
            await this.ctx.storage.setAlarm(now + TOMBSTONE_RETENTION_MS);
        } else if (expiresAt !== undefined) {
            await this.ctx.storage.setAlarm(expiresAt);
        } else {
            await this.ctx.storage.deleteAlarm();
        }
        await this.closeAllSockets(4003, "Ride session ended.");
    }

    private async closeAllSockets(code: number, reason: string): Promise<void> {
        for (const socket of this.ctx.getWebSockets()) closeSocket(socket, code, reason);
    }

    private async handleShare(request: Request): Promise<Response> {
        const now = Date.now();
        const readShare = async (store: DurableObjectStorage | DurableObjectTransaction) => ({
            music: (await store.get(EXPIRY_KEY)) !== undefined || (await store.get(OWNER_HASH_KEY)) !== undefined,
            revoked: await store.get<boolean>(REVOKED_KEY),
            expiresAt: await store.get<number>(SHARE_EXPIRY_KEY),
            ownerHash: await store.get<string>(SHARE_OWNER_KEY),
        });
        // Fast rejection for music IDs; repeat transactionally for every mutation
        // to prevent races between initial music and tracking creation.
        const initial = await readShare(this.ctx.storage);
        if (initial.music) return response(409, "Room ID is reserved for music.");
        if (initial.revoked || (typeof initial.expiresAt === "number" && initial.expiresAt <= now)) {
            if (request.method === "DELETE") return new Response(null, { status: 204 });
            return response(410, "This tracking link has expired.");
        }

        if (request.method === "GET") {
            return this.ctx.storage.transaction(async (transaction) => {
                const current = await readShare(transaction);
                if (current.music) return response(409, "Room ID is reserved for music.");
                if (current.revoked || (typeof current.expiresAt === "number" && current.expiresAt <= Date.now())) return response(410, "This tracking link has expired.");
                const payload = await transaction.get<Record<string, unknown>>(SHARE_DATA_KEY);
                if (!payload) return response(404, "Ride tracking not found.");
                return new Response(JSON.stringify(payload), { status: 200, headers: {
                    "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store", "X-Content-Type-Options": "nosniff",
                } });
            });
        }

        const bearer = readBearer(request);
        if (!bearer) return response(401, "Share write authorization required.");
        const providedHash = await sha256Hex(bearer);
        if (request.method === "DELETE") {
            return this.ctx.storage.transaction(async (transaction) => {
                const current = await readShare(transaction);
                if (current.music) return response(409, "Room ID is reserved for music.");
                if (current.revoked || (typeof current.expiresAt === "number" && current.expiresAt <= Date.now())) return new Response(null, { status: 204 });
                if (!current.ownerHash) return response(404, "Ride tracking not found.");
                if (!constantTimeEqual(providedHash, current.ownerHash)) return response(403, "Invalid share authorization.");
                await transaction.delete([SHARE_DATA_KEY, SHARE_OWNER_KEY, SHARE_EXPIRY_KEY]);
                await transaction.put(REVOKED_KEY, true);
                await transaction.put(REVOKED_AT_KEY, Date.now());
                return new Response(null, { status: 204 });
            });
        }

        if (request.method !== "PUT") return methodNotAllowed("GET, PUT, DELETE");

        const rawText = await request.text();
        if (rawText.length > 16 * 1024) return response(413, "Payload too large.");
        let parsed: Record<string, unknown>;
        try {
            const value = JSON.parse(rawText);
            if (!value || typeof value !== "object" || Array.isArray(value)) throw new Error("invalid");
            parsed = value as Record<string, unknown>;
        } catch {
            return response(400, "Invalid JSON payload.");
        }

        const ALLOWED_STATUSES = new Set([
            "assigned", "driver_en_route", "arrived", "in_progress", "completed", "cancelled",
        ]);
        const rawStatus = typeof parsed.status === "string" ? parsed.status : "in_progress";
        const status = ALLOWED_STATUSES.has(rawStatus) ? rawStatus : "in_progress";
        const active = parsed.active === true && status !== "completed" && status !== "cancelled";
        const destination = typeof parsed.destination === "string" ? parsed.destination.trim().slice(0, 80) : "";
        const driverName = typeof parsed.driverName === "string" ? parsed.driverName.trim().slice(0, 60) : "";
        const etaMinutes = typeof parsed.etaMinutes === "number" && Number.isFinite(parsed.etaMinutes)
            ? Math.max(0, Math.min(360, Math.round(parsed.etaMinutes)))
            : 0;
        const startedAtMs = typeof parsed.startedAtMs === "number" && Number.isFinite(parsed.startedAtMs)
            ? Math.max(0, Math.round(parsed.startedAtMs))
            : now;
        const updatedAtMs = now;
        const routePoints: Array<[number, number]> = [];
        if (Array.isArray(parsed.routePoints)) {
            for (const entry of parsed.routePoints.slice(-120)) {
                if (!Array.isArray(entry) || entry.length !== 2) continue;
                const lat = Number(entry[0]);
                const lng = Number(entry[1]);
                if (Number.isFinite(lat) && Number.isFinite(lng) && lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180) {
                    routePoints.push([Number(lat.toFixed(6)), Number(lng.toFixed(6))]);
                }
            }
        }

        const sanitized = {
            active,
            status,
            destination,
            driverName,
            etaMinutes,
            startedAtMs,
            updatedAtMs,
            routePoints,
        };
        const expiresAt = now + SHARE_TTL_MS;
        const saved = await this.ctx.storage.transaction(async (transaction) => {
            const current = await readShare(transaction);
            if (current.music) return response(409, "Room ID is reserved for music.");
            if (current.revoked || (typeof current.expiresAt === "number" && current.expiresAt <= Date.now())) return response(410, "This tracking link has expired.");
            if (current.ownerHash && !constantTimeEqual(providedHash, current.ownerHash)) return response(403, "Invalid share authorization.");
            await transaction.put(SHARE_OWNER_KEY, providedHash);
            await transaction.put(SHARE_DATA_KEY, sanitized);
            await transaction.put(SHARE_EXPIRY_KEY, expiresAt);
            return null;
        });
        if (saved !== null) return saved;
        await this.ctx.storage.setAlarm(expiresAt);

        return new Response(JSON.stringify({ ok: true, active, expiresAt }), {
            status: 200,
            headers: {
                "Content-Type": "application/json; charset=utf-8",
                "Cache-Control": "no-store",
                "X-Content-Type-Options": "nosniff",
            },
        });
    }
}

function isRoomId(value: string | undefined): value is string {
    if (!value || !/^[A-Za-z0-9_-]{43}$/.test(value)) return false;
    return decodeBase64Url(value)?.byteLength === 32;
}

function parseExpiry(value: string | null): number | null {
    if (!value || !/^\d{10}$/.test(value)) return null;
    const seconds = Number(value);
    return Number.isSafeInteger(seconds) ? seconds : null;
}

function readBearer(request: Request): string | null {
    const value = request.headers.get("Authorization");
    const match = value?.match(/^Bearer ([A-Za-z0-9_-]{43})$/);
    if (!match || decodeBase64Url(match[1])?.byteLength !== 32) return null;
    return match[1];
}

async function sha256Hex(value: string): Promise<string> {
    const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value)));
    return Array.from(digest, (byte) => byte.toString(16).padStart(2, "0")).join("");
}

function constantTimeEqual(left: string, right: string): boolean {
    if (left.length !== right.length) return false;
    let difference = 0;
    for (let index = 0; index < left.length; index += 1) {
        difference |= left.charCodeAt(index) ^ right.charCodeAt(index);
    }
    return difference === 0;
}

function decodeBase64Url(value: string): Uint8Array | null {
    if (!/^[A-Za-z0-9_-]+$/.test(value)) return null;
    try {
        const base64 = value.replace(/-/g, "+").replace(/_/g, "/");
        const padded = base64 + "=".repeat((4 - (base64.length % 4)) % 4);
        const binary = atob(padded);
        const decoded = Uint8Array.from(binary, (character) => character.charCodeAt(0));
        return encodeBase64Url(decoded) === value ? decoded : null;
    } catch {
        return null;
    }
}

function encodeBase64Url(value: Uint8Array): string {
    let binary = "";
    for (const byte of value) binary += String.fromCharCode(byte);
    return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function isEncryptedEnvelope(text: string): boolean {
    let value: unknown;
    try {
        value = JSON.parse(text);
    } catch {
        return false;
    }
    if (typeof value !== "object" || value === null || Array.isArray(value)) return false;
    const envelope = value as Record<string, unknown>;
    const keys = Object.keys(envelope);
    if (keys.length !== 3 || !keys.every((key) => key === "v" || key === "n" || key === "c")) return false;
    if (envelope.v !== 1 || typeof envelope.n !== "string" || typeof envelope.c !== "string") return false;
    const nonce = decodeBase64Url(envelope.n);
    const ciphertext = decodeBase64Url(envelope.c);
    return nonce?.byteLength === 12 && ciphertext != null && ciphertext.byteLength >= 16 && ciphertext.byteLength <= MAX_FRAME_BYTES;
}

function attachmentRole(socket: WebSocket): Role | null {
    const attachment = socket.deserializeAttachment() as SocketAttachment | null;
    return attachment?.role === "tablet" || attachment?.role === "rider" ? attachment.role : null;
}

function closeSocket(socket: WebSocket, code: number, reason: string): void {
    if (socket.readyState === WebSocket.CLOSING || socket.readyState === WebSocket.CLOSED) return;
    try {
        socket.close(code, reason.slice(0, 120));
    } catch {
        // The socket may have closed between the readiness check and close().
    }
}

function isValidCloseCode(code: number): boolean {
    return Number.isInteger(code) && code >= 1000 && code <= 4999 && ![1004, 1005, 1006, 1015].includes(code);
}

function response(status: number, message: string, extraHeaders?: HeadersInit): Response {
    const headers = new Headers(extraHeaders);
    headers.set("Content-Type", "application/json; charset=utf-8");
    headers.set("Cache-Control", "no-store");
    headers.set("X-Content-Type-Options", "nosniff");
    return new Response(JSON.stringify({ error: message }), { status, headers });
}

function methodNotAllowed(allow: string): Response {
    return response(405, "Method not allowed.", { Allow: allow });
}
