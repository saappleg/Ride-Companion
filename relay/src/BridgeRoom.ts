import { DurableObject } from "cloudflare:workers";
import type { Env } from "./RemoteRoom";

type BridgeRole = "phone" | "tablet";

interface BridgeAttachment {
    role: BridgeRole;
    windowStartedAt: number;
    messageCount: number;
    byteCount: number;
}

const TOKEN_HASH_KEY = "bridgeTokenHash";
const ROOM_TTL_MS = 30 * 24 * 60 * 60 * 1000;
const MAX_BRIDGE_FRAME_BYTES = 512 * 1024;
const RATE_WINDOW_MS = 60 * 1000;
const TABLET_MAX_MESSAGES_PER_WINDOW = 400;
const TABLET_MAX_BYTES_PER_WINDOW = 2 * 1024 * 1024;
const PHONE_MAX_MESSAGES_PER_WINDOW = 900;
const PHONE_MAX_BYTES_PER_WINDOW = 8 * 1024 * 1024;
const PRESENCE_PREFIX = '{"rc":"presence"';
const PHONE_OFFLINE_FRAME = '{"rc":"phoneOffline"}';

export const BRIDGE_CAPABILITY_VERSION = 1;

/**
 * A paired phone-to-tablet relay room. Both sides authenticate with the same
 * random bearer token that was shared over the paired Bluetooth link. Frames
 * are end-to-end encrypted JSON envelopes that this room forwards unchanged
 * and never stores. Only the token hash is persisted, until the room expires
 * after 30 days without the phone reconnecting.
 */
export class BridgeRoom extends DurableObject<Env> {
    async fetch(request: Request): Promise<Response> {
        const url = new URL(request.url);
        const pathParts = url.pathname.split("/").filter(Boolean);
        if (pathParts.length !== 2 || pathParts[0] !== "bridge" || !isRoomId(pathParts[1])) {
            return response(404, "Not found.");
        }
        if (request.method !== "GET") return methodNotAllowed("GET");
        if (request.headers.get("Upgrade")?.toLowerCase() !== "websocket") {
            return response(426, "WebSocket upgrade required.", { Upgrade: "websocket" });
        }

        const role = url.searchParams.get("role");
        if (role !== "phone" && role !== "tablet") return response(400, "Invalid bridge role.");
        const token = readBearer(request);
        if (!token) return response(401, "Bridge authorization required.");

        const tokenHash = await sha256Hex(token);
        const storedHash = await this.ctx.storage.get<string>(TOKEN_HASH_KEY);
        if (storedHash !== undefined && !constantTimeEqual(storedHash, tokenHash)) {
            return response(401, "Invalid bridge authorization.");
        }
        if (storedHash === undefined) {
            if (role !== "phone") return response(503, "Phone is not online.");
            await this.ctx.storage.put(TOKEN_HASH_KEY, tokenHash);
        }

        const sockets = this.ctx.getWebSockets();
        if (role === "tablet" && !sockets.some((socket) =>
            attachmentRole(socket) === "phone" && socket.readyState === WebSocket.OPEN
        )) {
            return response(503, "Phone is not online.");
        }
        for (const socket of sockets) {
            if (attachmentRole(socket) === role) closeSocket(socket, 4001, "Replaced by a newer connection.");
        }

        const pair = new WebSocketPair();
        const client = pair[0];
        const server = pair[1];
        const attachment: BridgeAttachment = {
            role,
            windowStartedAt: Date.now(),
            messageCount: 0,
            byteCount: 0,
        };
        server.serializeAttachment(attachment);
        this.ctx.acceptWebSocket(server);
        await this.ctx.storage.setAlarm(Date.now() + ROOM_TTL_MS);
        if (role === "tablet") this.notifyPhonePresence(true);
        return new Response(null, { status: 101, webSocket: client });
    }

    async webSocketMessage(socket: WebSocket, message: string | ArrayBuffer): Promise<void> {
        const attachment = socket.deserializeAttachment() as BridgeAttachment | null;
        if (!attachment || (attachment.role !== "phone" && attachment.role !== "tablet")) {
            closeSocket(socket, 1008, "Invalid connection state.");
            return;
        }
        if ((await this.ctx.storage.get<string>(TOKEN_HASH_KEY)) === undefined) {
            closeSocket(socket, 4003, "Bridge room ended.");
            return;
        }
        if (typeof message !== "string") {
            closeSocket(socket, 1003, "Text frames only.");
            return;
        }
        const byteLength = new TextEncoder().encode(message).byteLength;
        if (byteLength === 0 || byteLength > MAX_BRIDGE_FRAME_BYTES) {
            closeSocket(socket, 1009, "Message is too large.");
            return;
        }
        if (!this.withinRateLimit(socket, attachment, byteLength)) {
            closeSocket(socket, 1008, "Too many messages.");
            return;
        }

        const targetRole: BridgeRole = attachment.role === "phone" ? "tablet" : "phone";
        const targets = this.ctx.getWebSockets().filter((candidate) =>
            candidate !== socket && attachmentRole(candidate) === targetRole && candidate.readyState === WebSocket.OPEN
        );
        if (targets.length === 0) {
            if (attachment.role === "tablet") closeSocket(socket, 1013, "Phone is disconnected.");
            return;
        }
        // Payloads are end-to-end encrypted by the phone and tablet. The relay
        // forwards them without decoding and never writes them to storage.
        for (const target of targets) {
            try { target.send(message); } catch { closeSocket(target, 1011, "Connection error."); }
        }
    }

    async webSocketClose(
        socket: WebSocket,
        code: number,
        reason: string,
        _wasClean: boolean,
    ): Promise<void> {
        const attachment = socket.deserializeAttachment() as BridgeAttachment | null;
        if (attachment?.role === "phone") this.phoneGone(socket);
        if (attachment?.role === "tablet") this.tabletGone(socket);
        if (isValidCloseCode(code)) closeSocket(socket, code, reason.slice(0, 120));
        else closeSocket(socket, 1000, "Connection closed.");
    }

    async webSocketError(socket: WebSocket): Promise<void> {
        const attachment = socket.deserializeAttachment() as BridgeAttachment | null;
        closeSocket(socket, 1011, "Connection error.");
        if (attachment?.role === "phone") this.phoneGone(socket);
        if (attachment?.role === "tablet") this.tabletGone(socket);
    }

    async alarm(): Promise<void> {
        for (const socket of this.ctx.getWebSockets()) closeSocket(socket, 4003, "Bridge room ended.");
        await this.ctx.storage.deleteAll();
    }

    private phoneGone(socket: WebSocket): void {
        const anotherPhoneOnline = this.ctx.getWebSockets().some((candidate) =>
            candidate !== socket && attachmentRole(candidate) === "phone" && candidate.readyState === WebSocket.OPEN
        );
        if (anotherPhoneOnline) return;
        for (const candidate of this.ctx.getWebSockets()) {
            if (candidate !== socket && attachmentRole(candidate) === "tablet" && candidate.readyState === WebSocket.OPEN) {
                // Tell the tablet explicitly before closing so it falls back to
                // Bluetooth even if the close frame is delayed.
                try { candidate.send(PHONE_OFFLINE_FRAME); } catch { /* closeSocket handles it */ }
                closeSocket(candidate, 1013, "Phone is disconnected.");
            }
        }
    }

    private tabletGone(socket: WebSocket): void {
        const tabletStillOnline = this.ctx.getWebSockets().some((candidate) =>
            candidate !== socket && attachmentRole(candidate) === "tablet" && candidate.readyState === WebSocket.OPEN
        );
        if (!tabletStillOnline) this.notifyPhonePresence(false);
    }

    private notifyPhonePresence(online: boolean): void {
        const phone = this.ctx.getWebSockets().find((candidate) =>
            attachmentRole(candidate) === "phone" && candidate.readyState === WebSocket.OPEN
        );
        if (!phone) return;
        try { phone.send(`${PRESENCE_PREFIX},"tablet":${online}}`); } catch { /* phone will reconnect */ }
    }

    private withinRateLimit(socket: WebSocket, attachment: BridgeAttachment, byteLength: number): boolean {
        const now = Date.now();
        if (now - attachment.windowStartedAt >= RATE_WINDOW_MS) {
            attachment.windowStartedAt = now;
            attachment.messageCount = 0;
            attachment.byteCount = 0;
        }
        const maxMessages = attachment.role === "tablet" ? TABLET_MAX_MESSAGES_PER_WINDOW : PHONE_MAX_MESSAGES_PER_WINDOW;
        const maxBytes = attachment.role === "tablet" ? TABLET_MAX_BYTES_PER_WINDOW : PHONE_MAX_BYTES_PER_WINDOW;
        attachment.messageCount += 1;
        attachment.byteCount += byteLength;
        if (attachment.messageCount > maxMessages || attachment.byteCount > maxBytes) return false;
        socket.serializeAttachment(attachment);
        return true;
    }
}

function isRoomId(value: string | undefined): value is string {
    if (!value || !/^[A-Za-z0-9_-]{43}$/.test(value)) return false;
    return decodeBase64Url(value)?.byteLength === 32;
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
        let roundTrip = "";
        for (const byte of decoded) roundTrip += String.fromCharCode(byte);
        const canonical = btoa(roundTrip).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
        return canonical === value ? decoded : null;
    } catch {
        return null;
    }
}

function attachmentRole(socket: WebSocket): BridgeRole | null {
    const attachment = socket.deserializeAttachment() as BridgeAttachment | null;
    return attachment?.role === "phone" || attachment?.role === "tablet" ? attachment.role : null;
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
