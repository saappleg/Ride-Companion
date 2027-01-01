"""Local smoke test for the phone-tablet internet bridge and /advertise page.

Usage: RELAY_BASE=http://127.0.0.1:8787 python3 tests/bridge-smoke.py
RELAY_BASE can also be the deployed Worker origin. Needs a running relay (`npm run dev`
locally) and the `websockets` + `cryptography` packages.
"""
import asyncio
import base64
import json
import os
import sys
import urllib.error
import urllib.request

import websockets
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

BASE = os.environ.get("RELAY_BASE", "http://127.0.0.1:8787").rstrip("/")
WS = BASE.replace("http://", "ws://").replace("https://", "wss://")
# Cloudflare rejects the default Python-urllib user agent (error 1010) on the deployed Worker.
USER_AGENT = {"User-Agent": "RideCompanionBridgeSmoke/1.0"}


def with_user_agent(headers=None):
    return {**USER_AGENT, **(headers or {})}


def token():
    return base64.urlsafe_b64encode(os.urandom(32)).rstrip(b"=").decode()


def b64(value):
    return base64.urlsafe_b64encode(value).rstrip(b"=").decode()


def pad(value):
    return value + "=" * (-len(value) % 4)


def envelope(key_b64, payload):
    nonce = os.urandom(12)
    ciphertext = AESGCM(base64.urlsafe_b64decode(pad(key_b64))).encrypt(nonce, payload.encode(), None)
    return json.dumps({"v": 1, "n": b64(nonce), "c": b64(ciphertext)}, separators=(",", ":"))


def decrypt_text(key_b64, text):
    packet = json.loads(text)
    assert packet["v"] == 1, packet
    nonce = base64.urlsafe_b64decode(pad(packet["n"]))
    ciphertext = base64.urlsafe_b64decode(pad(packet["c"]))
    return AESGCM(base64.urlsafe_b64decode(pad(key_b64))).decrypt(nonce, ciphertext, None).decode()


def http(method, path, headers=None):
    request = urllib.request.Request(BASE + path, method=method, headers=with_user_agent(headers))
    try:
        with urllib.request.urlopen(request, timeout=10) as response:
            return response.status, response.read().decode()
    except urllib.error.HTTPError as error:
        return error.code, error.read().decode()


async def expect_reject(url, headers, status):
    try:
        async with websockets.connect(url, additional_headers=with_user_agent(headers), open_timeout=10):
            raise AssertionError(f"expected HTTP {status}")
    except websockets.exceptions.InvalidStatus as error:
        assert error.response.status_code == status, f"expected {status}, got {error.response.status_code}"


async def expect_close(ws, code, timeout=5):
    try:
        while True:
            await asyncio.wait_for(ws.recv(), timeout)
    except websockets.exceptions.ConnectionClosed as error:
        assert error.rcvd is not None and error.rcvd.code == code, f"expected close {code}, got {error.rcvd}"
    except asyncio.TimeoutError as error:
        raise AssertionError(f"expected close {code}") from error


async def main():
    status, body = http("GET", "/health")
    health = json.loads(body)
    assert status == 200 and health["capabilities"]["bridgeVersion"] == 1
    assert health["capabilities"]["advertisePage"] == 1

    status, page = http("GET", "/advertise")
    assert status == 200 and page.lstrip().lower().startswith("<!doctype html"), status
    assert "https://buy.stripe.com/00weVdcLX0z53AQ0VU6wE00" in page
    assert "https://buy.stripe.com/cNi9AT9zL6Xtefu5ca6wE01" in page
    assert "$10" in page and "$20" in page

    room, auth, key = token(), token(), token()
    other = token()
    tablet_url = f"{WS}/bridge/{room}?role=tablet"
    phone_url = f"{WS}/bridge/{room}?role=phone"
    good = {"Authorization": f"Bearer {auth}"}
    bad = {"Authorization": f"Bearer {other}"}

    status, _ = http("GET", f"/bridge/{room}")
    assert status == 426, status
    status, _ = http("GET", "/bridge/not-valid")
    assert status == 404, status
    await expect_reject(phone_url, {}, 401)
    await expect_reject(tablet_url, good, 503)

    phone = await websockets.connect(phone_url, additional_headers=with_user_agent(good))
    await expect_reject(tablet_url, bad, 401)
    await expect_reject(phone_url, bad, 401)
    tablet = await websockets.connect(tablet_url, additional_headers=with_user_agent(good))
    presence = json.loads(await asyncio.wait_for(phone.recv(), 3))
    assert presence == {"rc": "presence", "tablet": True}, presence

    outbound = envelope(key, json.dumps({"kind": "search", "query": "fictional song"}))
    await phone.send(outbound)
    forwarded = await asyncio.wait_for(tablet.recv(), 3)
    assert forwarded == outbound
    assert json.loads(decrypt_text(key, forwarded))["query"] == "fictional song"

    reply = envelope(key, json.dumps({"kind": "catalog", "items": [1, 2, 3]}))
    await tablet.send(reply)
    assert await asyncio.wait_for(phone.recv(), 3) == reply
    assert json.loads(decrypt_text(key, reply))["items"] == [1, 2, 3]

    big_payload = json.dumps({"kind": "playerArtwork", "artwork": b64(os.urandom(280 * 1024))})
    big = envelope(key, big_payload)
    assert len(big.encode()) < 512 * 1024
    await phone.send(big)
    assert await asyncio.wait_for(tablet.recv(), 5) == big

    await tablet.close()
    presence = json.loads(await asyncio.wait_for(phone.recv(), 3))
    assert presence == {"rc": "presence", "tablet": False}, presence
    tablet = await websockets.connect(tablet_url, additional_headers=with_user_agent(good))
    presence = json.loads(await asyncio.wait_for(phone.recv(), 3))
    assert presence == {"rc": "presence", "tablet": True}, presence

    # Phone leaving closes the tablet so it can fall back to Bluetooth.
    await phone.close()
    await expect_close(tablet, 1013)
    await tablet.close()

    # The room outlives the phone briefly; tablet is refused until phone returns.
    await expect_reject(tablet_url, good, 503)
    phone = await websockets.connect(phone_url, additional_headers=with_user_agent(good))
    tablet = await websockets.connect(tablet_url, additional_headers=with_user_agent(good))
    presence = json.loads(await asyncio.wait_for(phone.recv(), 3))
    assert presence == {"rc": "presence", "tablet": True}, presence

    # Oversize frames close the sender and tell the tablet the phone is offline
    # (the tablet client then closes its own socket so it can fall back to BLE).
    await phone.send("x" * (512 * 1024 + 10))
    await expect_close(phone, 1009)
    notice = await asyncio.wait_for(tablet.recv(), 4)
    assert json.loads(notice) == {"rc": "phoneOffline"}, notice
    await tablet.close()

    room2, auth2, key2 = token(), token(), token()
    headers2 = {"Authorization": f"Bearer {auth2}"}
    p2 = await websockets.connect(f"{WS}/bridge/{room2}?role=phone", additional_headers=with_user_agent(headers2))
    t2 = await websockets.connect(f"{WS}/bridge/{room2}?role=tablet", additional_headers=with_user_agent(headers2))
    await asyncio.wait_for(p2.recv(), 3)
    await t2.send("y" * (512 * 1024 + 10))
    await expect_close(t2, 1009)
    assert json.loads(await asyncio.wait_for(p2.recv(), 3)) == {"rc": "presence", "tablet": False}
    await p2.close()

    print("bridge and advertise smoke tests passed")


if __name__ == "__main__":
    try:
        asyncio.run(main())
    except Exception:
        import traceback
        traceback.print_exc()
        sys.exit(1)
