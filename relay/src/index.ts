import { CAR_JAM_CAPABILITY_VERSION, MAX_JAM_GUESTS, RemoteRoom, type Env } from "./RemoteRoom";
import { BRIDGE_CAPABILITY_VERSION, BridgeRoom } from "./BridgeRoom";

export { BridgeRoom, RemoteRoom };

const ROOM_ID_PATTERN = /^[A-Za-z0-9_-]{43}$/;

export default {
    async fetch(request: Request, env: Env): Promise<Response> {
        const url = new URL(request.url);
        const parts = url.pathname.split("/").filter(Boolean);

        if (parts.length === 1 && parts[0] === "health") {
            if (request.method !== "GET") return methodNotAllowed("GET");
            return jsonResponse(200, {
                status: "ok",
                capabilities: {
                    carJamVersion: CAR_JAM_CAPABILITY_VERSION,
                    carJamMaxGuests: MAX_JAM_GUESTS,
                    bridgeVersion: BRIDGE_CAPABILITY_VERSION,
                    advertisePage: 1,
                },
            });
        }
        if (parts.length === 1 && parts[0] === "advertise") {
            if (request.method !== "GET") return methodNotAllowed("GET");
            return serveAssetPage(request, env, "/advertise.html", "Advertise page is temporarily unavailable.");
        }
        if (parts.length === 2 && parts[0] === "bridge") {
            if (!isRoomId(parts[1])) return notFound();
            if (request.method !== "GET") return methodNotAllowed("GET");
            if (request.headers.get("Upgrade")?.toLowerCase() !== "websocket") {
                return jsonResponse(426, { error: "WebSocket upgrade required." }, { Upgrade: "websocket" });
            }
            const bridge = env.BRIDGES.get(env.BRIDGES.idFromName(`bridge:${parts[1]}`));
            return bridge.fetch(request);
        }
        if (parts.length !== 2) return notFound();

        const [route, roomId] = parts;
        if (!isRoomId(roomId)) return notFound();

        if (route === "r") {
            if (request.method !== "GET") return methodNotAllowed("GET");
            return serveAssetPage(request, env, "/remote.html", "Remote page is temporarily unavailable.");
        }
        if (route === "follow") {
            if (request.method !== "GET") return methodNotAllowed("GET");
            return serveAssetPage(request, env, "/follow.html", "Tracking page is temporarily unavailable.");
        }

        if (route !== "ws" && route !== "revoke" && route !== "status" && route !== "share") return notFound();

        const room = env.ROOMS.get(env.ROOMS.idFromName(roomId));
        if (route === "share") {
            if (request.method !== "GET" && request.method !== "PUT" && request.method !== "DELETE") {
                return methodNotAllowed("GET, PUT, DELETE");
            }
            return room.fetch(request);
        }
        if (route === "status") {
            if (request.method !== "GET") return methodNotAllowed("GET");
            return room.fetch(request);
        }
        if (route === "ws") {
            if (request.method !== "GET") return methodNotAllowed("GET");
            if (request.headers.get("Upgrade")?.toLowerCase() !== "websocket") {
                return jsonResponse(426, { error: "WebSocket upgrade required." }, { Upgrade: "websocket" });
            }
            const role = url.searchParams.get("role");
            if (role !== "tablet" && role !== "rider") {
                return jsonResponse(400, { error: "Invalid connection role." });
            }
            return room.fetch(request);
        }

        if (request.method !== "DELETE") return methodNotAllowed("DELETE");
        return room.fetch(request);
    },
} satisfies ExportedHandler<Env>;

function isRoomId(value: string): boolean {
    if (!ROOM_ID_PATTERN.test(value)) return false;
    const decoded = decodeBase64Url(value);
    return decoded?.byteLength === 32;
}

async function serveAssetPage(
    request: Request,
    env: Env,
    assetPath: string,
    errorMessage: string,
): Promise<Response> {
    const url = new URL(request.url);
    const assetUrl = new URL(assetPath, url.origin);
    const asset = await env.ASSETS.fetch(new Request(assetUrl, { method: "GET" }));
    if (!asset.ok) return jsonResponse(503, { error: errorMessage });

    const nonce = createCspNonce();
    const nonceAsset = new HTMLRewriter()
        .on("style", {
            element(element) {
                element.setAttribute("nonce", nonce);
            },
        })
        .on("script", {
            element(element) {
                element.setAttribute("nonce", nonce);
            },
        })
        .transform(asset);

    const headers = new Headers(nonceAsset.headers);
    headers.delete("Content-Encoding");
    headers.delete("Content-Length");
    headers.delete("Content-MD5");
    headers.delete("ETag");
    headers.delete("Last-Modified");
    headers.set("Cache-Control", "no-store, max-age=0");
    headers.set("Referrer-Policy", "no-referrer");
    headers.set("X-Content-Type-Options", "nosniff");
    headers.set("X-Frame-Options", "DENY");
    headers.set("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
    headers.set("Cross-Origin-Opener-Policy", "same-origin");
    headers.set("Cross-Origin-Resource-Policy", "same-origin");
    const websocketSource = url.protocol === "https:" ? `wss://${url.host}` : `ws://${url.host}`;
    headers.set(
        "Content-Security-Policy",
        [
            "default-src 'none'",
            "base-uri 'none'",
            "form-action 'none'",
            "frame-ancestors 'none'",
            "object-src 'none'",
            "img-src 'self' data:",
            `style-src 'self' 'nonce-${nonce}'`,
            "style-src-attr 'none'",
            `script-src 'self' 'nonce-${nonce}'`,
            "script-src-attr 'none'",
            `connect-src 'self' ${websocketSource}`,
        ].join("; "),
    );
    if (url.protocol === "https:") {
        headers.set("Strict-Transport-Security", "max-age=31536000");
    }

    return new Response(nonceAsset.body, {
        status: nonceAsset.status,
        statusText: nonceAsset.statusText,
        headers,
    });
}

function createCspNonce(): string {
    let binary = "";
    for (const byte of crypto.getRandomValues(new Uint8Array(18))) {
        binary += String.fromCharCode(byte);
    }
    return btoa(binary);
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

function notFound(): Response {
    return jsonResponse(404, { error: "Not found." });
}

function methodNotAllowed(allow: string): Response {
    return jsonResponse(405, { error: "Method not allowed." }, { Allow: allow });
}

function jsonResponse(status: number, value: unknown, extraHeaders?: HeadersInit): Response {
    const headers = new Headers(extraHeaders);
    headers.set("Content-Type", "application/json; charset=utf-8");
    headers.set("Cache-Control", "no-store");
    headers.set("X-Content-Type-Options", "nosniff");
    return new Response(JSON.stringify(value), { status, headers });
}
