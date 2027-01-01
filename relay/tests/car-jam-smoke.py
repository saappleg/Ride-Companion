"""Local-only relay and browser smoke. Requires websockets, cryptography and Playwright.

Run against `wrangler dev --local` on loopback. No live music or service credentials.
"""
import asyncio
import base64
import io
import json
import os
import secrets
import time
import urllib.request
import urllib.error
from pathlib import Path

import websockets
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from playwright.async_api import async_playwright
from PIL import Image, ImageDraw

BASE = os.environ.get('CAR_JAM_TEST_URL', 'http://127.0.0.1:8797')
assert BASE.startswith('http://127.0.0.1:'), 'Never test production with this fixture'
WS_BASE = BASE.replace('http:', 'ws:')
ART_DIR = Path(os.environ.get('CAR_JAM_SCREENSHOTS', '/tmp/carjam-screenshots'))
ART_DIR.mkdir(parents=True, exist_ok=True)


def token(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b'=').decode()


def decode(value: str) -> bytes:
    return base64.urlsafe_b64decode(value + '=' * (-len(value) % 4))


def sealed(key: bytes, payload: dict) -> str:
    nonce = secrets.token_bytes(12)
    ciphertext = AESGCM(key).encrypt(nonce, json.dumps(payload).encode(), None)
    return json.dumps({'v': 1, 'n': token(nonce), 'c': token(ciphertext)})


def opened(key: bytes, envelope: str) -> dict:
    frame = json.loads(envelope)
    return json.loads(AESGCM(key).decrypt(decode(frame['n']), decode(frame['c']), None))


async def http(path: str, method='GET', owner=None, body=None):
    def request():
        headers = {'Authorization': f'Bearer {owner}'} if owner else {}
        if body is not None: headers["Content-Type"] = "application/json"
        req = urllib.request.Request(BASE + path, method=method, headers=headers, data=json.dumps(body).encode() if body is not None else None)
        try:
            with urllib.request.urlopen(req, timeout=10) as response:
                return response.status, response.read(), response.headers
        except urllib.error.HTTPError as response:
            return response.code, response.read(), response.headers
    return await asyncio.to_thread(request)


async def tablet(room, owner, expiry, mode='jam'):
    suffix = '&mode=jam' if mode == 'jam' else ''
    return await websockets.connect(f'{WS_BASE}/ws/{room}?role=tablet&exp={expiry}{suffix}', additional_headers={'Authorization': f'Bearer {owner}'}, proxy=None,close_timeout=2)


async def rider(room):
    return await websockets.connect(f'{WS_BASE}/ws/{room}?role=rider', proxy=None,close_timeout=2)


async def receive(ws):
    return await asyncio.wait_for(ws.recv(), 5)


async def protocol_test():
    room, owner, key = token(secrets.token_bytes(32)), token(secrets.token_bytes(32)), secrets.token_bytes(32)
    expiry = int(time.time()) + 3600
    assert (await http(f'/status/{room}'))[0] == 410
    t = await tablet(room, owner, expiry)
    assert t.response.headers['X-Ride-Companion-Car-Jam'] == '1'
    attacker = token(secrets.token_bytes(32))
    for method in ('GET', 'PUT', 'DELETE'):
        status, _, _ = await http(f'/share/{room}', method, attacker, {'active': True} if method == 'PUT' else None)
        assert status == 409, (method, status)
    assert (await http(f'/status/{room}'))[0] == 200
    clients = [await rider(room) for _ in range(5)]
    assert (await http(f'/status/{room}'))[0] == 429
    try:
        await rider(room)
        raise AssertionError('sixth guest was accepted')
    except websockets.exceptions.InvalidStatus as ex:
        assert ex.response.status_code == 429, ex
    command = sealed(key, {'v': 1, 'type': 'command', 'id': 'synthetic', 'action': 'state'})
    await clients[1].send(command)
    assert await receive(t) == command
    # Rider frames go to the tablet, never directly to another guest.
    try:
        await asyncio.wait_for(clients[0].recv(), .25)
        raise AssertionError('rider frame leaked directly to another rider')
    except TimeoutError:
        pass
    state = sealed(key, {'v': 1, 'type': 'state', 'payload': {'mode': 'jam'}})
    await t.send(state)
    assert all(frame == state for frame in await asyncio.gather(*(receive(ws) for ws in clients)))
    # Reconnect same authorized host; an old host's close must not evict the room.
    newer = await tablet(room, owner, expiry)
    await t.wait_closed()
    assert t.close_code == 4001
    await newer.send(state)
    assert all(frame == state for frame in await asyncio.gather(*(receive(ws) for ws in clients)))
    try:
        await tablet(room, owner, expiry, 'legacy')
        raise AssertionError('mode downgrade was allowed')
    except websockets.exceptions.InvalidStatus as ex:
        assert ex.response.status_code == 401
    # A real gap between tablet sockets must preserve the original rider sockets.
    await newer.close()
    await asyncio.sleep(.4)
    assert (await http(f'/status/{room}'))[0] == 503
    newer = await tablet(room, owner, expiry)
    await newer.send(state)
    assert all(frame == state for frame in await asyncio.gather(*(receive(ws) for ws in clients)))
    await clients[4].close()
    await asyncio.sleep(.2)
    assert (await http(f'/status/{room}'))[0] == 200
    clients[4] = await rider(room)
    assert (await http(f'/revoke/{room}', 'DELETE', token(secrets.token_bytes(32))))[0] == 401
    assert (await http(f'/revoke/{room}', 'DELETE', owner))[0] == 204
    await asyncio.gather(newer.wait_closed(), *(ws.wait_closed() for ws in clients))
    assert all(ws.close_code == 4003 for ws in clients)
    assert (await http(f'/status/{room}'))[0] == 410
    print('Jam relay: capacity, directional forwarding, authenticated mode, host reconnect, guest reconnect, revocation PASS')
    # Legacy remains single-rider and older unmodeled clients keep their existing replacement behavior.
    room, owner = token(secrets.token_bytes(32)), token(secrets.token_bytes(32))
    t = await tablet(room, owner, expiry, 'legacy'); assert t.response.headers.get('X-Ride-Companion-Car-Jam') is None
    first = await rider(room); second = await rider(room)
    await first.wait_closed(); assert first.close_code == 4001
    await second.send(command); assert await receive(t) == command
    await http(f'/revoke/{room}', 'DELETE', owner)
    await asyncio.gather(second.wait_closed(), t.wait_closed())
    print('Legacy relay: one-rider replacement and encrypted forwarding PASS')
    # Separate tracking rooms retain their owner permissions but cannot be claimed by music.
    tracking, owner = token(secrets.token_bytes(32)), token(secrets.token_bytes(32))
    assert (await http(f'/share/{tracking}', 'PUT', owner, {'active': True, 'destination':'Synthetic destination'}))[0] == 200
    status, body, _ = await http(f'/share/{tracking}')
    assert status == 200 and json.loads(body)['destination'] == 'Synthetic destination'
    try:
        await tablet(tracking, token(secrets.token_bytes(32)), expiry)
        raise AssertionError('tracking room claimed as music')
    except websockets.exceptions.InvalidStatus as ex:
        assert ex.response.status_code == 409
    assert (await http(f'/share/{tracking}', 'DELETE', attacker))[0] == 403
    assert (await http(f'/share/{tracking}', 'DELETE', owner))[0] == 204
    print('Purpose isolation: music cannot be overwritten via tracking, separate tracking owner workflow preserved PASS')


def artwork(a, b, c):
    # Pure synthetic geometric album artwork; no remote assets or media.
    image = Image.new('RGB', (128, 128), a)
    draw = ImageDraw.Draw(image)
    draw.ellipse((15, 10, 118, 113), fill=b)
    draw.polygon([(0, 90), (65, 25), (128, 100), (128, 128), (0, 128)], fill=c)
    data = io.BytesIO(); image.save(data, 'JPEG', quality=78)
    return base64.b64encode(data.getvalue()).decode()


EXAMPLES = [
    {'id': 'song-a', 'title': 'Midnight in June', 'subtitle': 'The Fictional Pines · 3:21', 'type': 'Song', 'playable': True, 'artwork': artwork('#233e4d', '#7595a3', '#d8af80')},
    {'id': 'song-b', 'title': 'Window Light', 'subtitle': 'Paper Skyline · 3:50', 'type': 'Song', 'playable': True, 'artwork': artwork('#442a54', '#ba96c3', '#e7bb97')},
    {'id': 'song-c', 'title': 'Parallel Roads', 'subtitle': 'Atlas Fiction · 4:02', 'type': 'Song', 'playable': True, 'artwork': artwork('#2e564e', '#7dc8a4', '#dbbd65')},
    {'id': 'album-d', 'title': 'Evening Sketches', 'subtitle': 'Paper Skyline · 8 songs', 'type': 'Album', 'browsable': True, 'artwork': artwork('#d68d65', '#e7d4af', '#44373d')},
]


async def browser_test(shared=True, color='dark'):
    room, owner, key = token(secrets.token_bytes(32)), token(secrets.token_bytes(32)), secrets.token_bytes(32)
    expiry = int(time.time()) + 3600
    t = await tablet(room, owner, expiry, 'jam' if shared else 'legacy')
    state = {'mode':'jam','sharedSearch':shared,'language':'en','connection':'connected','query':'','category':'all','items':[],'loading':False,'hasMore':False,'requests':[], 'nowPlaying': {'title':'Quiet Streets','artist':'Fictional Ensemble','isPlaying':True,'artwork':artwork('#334e60','#7e9d8c','#d5b786')}}
    if not shared: state.update(categories=['all','songs'], canBrowse=False)
    seen=[]
    stale_sent=asyncio.Event()
    async def push_state():
        await t.send(sealed(key, {'v':1,'type':'state','payload':state}))
    async def ack(command, ok=True, message=''):
        await t.send(sealed(key, {'v':1,'type':'ack','id':command['id'],'ok':ok,'message':message}))
    async def host():
        async for envelope in t:
            cmd=opened(key,envelope); seen.append(cmd)
            action=cmd['action']
            if action=='state':
                await push_state()
            elif action=='search':
                await ack(cmd)
                state.update(query='earlier query',loading=False,items=[{'id':'stale','title':'Stale test result','subtitle':'Old synthetic result','type':'Song','playable':True}]); await push_state()
                stale_sent.set()
                await asyncio.sleep(.6)
                state.update(query=cmd['query'],loading=True,items=[]); await push_state()
                await asyncio.sleep(.15)
                state.update(loading=False,items=EXAMPLES if shared else EXAMPLES[:3]); await push_state()
            elif action=='queue':
                item=next(i for i in EXAMPLES if i['id']==cmd['itemId'])
                await asyncio.sleep(.2)
                state['requests'].append({k:item[k] for k in ['id','title','subtitle']})
                await ack(cmd,True,'Song added to the queue.'); await push_state()
            else:
                await ack(cmd,False,'Unsupported fixture action')
    host_task=asyncio.create_task(host())
    url=f'{BASE}/r/{room}?mode=jam' + ('' if shared else '&kind=remote') + f'#key={token(key)}'
    status, _, headers=await http(f'/r/{room}?mode=jam')
    assert status==200 and headers['Cache-Control'].startswith('no-store') and headers['Referrer-Policy']=='no-referrer' and 'nonce-' in headers['Content-Security-Policy']
    async with async_playwright() as p:
        browser=await p.chromium.launch(executable_path=os.environ.get('CAR_JAM_CHROMIUM') or None,args=['--no-sandbox'])
        page=await browser.new_page(viewport={'width':390,'height':844},device_scale_factor=1,is_mobile=True,has_touch=True,color_scheme=color,reduced_motion='reduce')
        errors=[]; page.on('pageerror', lambda e: errors.append(str(e)))
        await page.goto(url); await page.get_by_text('Jam connected',exact=True).wait_for(timeout=12000)
        assert await page.locator('.transport').is_hidden()
        assert await page.get_by_role('heading', name='Car Jam' if shared else 'Remote Jam', exact=True).is_visible()
        assert 'key=' not in page.url
        assert await page.get_by_text('This search is shared' if shared else 'Your search is private',exact=False).is_visible()
        assert await page.evaluate('document.documentElement.scrollWidth === window.innerWidth')
        await page.screenshot(path=str(ART_DIR/f'{color}-idle.png'),full_page=True)
        await page.locator('#query').fill('fictional'); await page.locator('#query').press('Enter')
        await asyncio.wait_for(stale_sent.wait(), 5)
        await asyncio.sleep(.15)
        assert await page.get_by_text('Stale test result',exact=True).count()==0
        await page.get_by_text('Midnight in June',exact=True).wait_for(timeout=12000)
        assert await page.locator('.play-action').count()==0
        if not shared: assert await page.get_by_role('button',name='Artists',exact=True).is_hidden()
        assert await page.evaluate('document.documentElement.scrollWidth === window.innerWidth')
        await page.locator('#query').blur()
        await page.screenshot(path=str(ART_DIR/f'{color}-results.png'))
        request=page.get_by_role('button',name='+ Request: Midnight in June',exact=True)
        await request.focus(); assert await request.evaluate('(el) => el === document.activeElement')
        await request.press('Enter'); await page.get_by_text('Song added to the queue.',exact=True).wait_for(timeout=12000)
        await page.get_by_text('Added this ride' if shared else 'Added this Jam',exact=True).wait_for()
        assert await page.locator('[data-item-id="song-a"][data-item-action="queue"]').is_disabled()
        snapshots = [c for c in seen if c['action']=='state']
        await page.evaluate("window.dispatchEvent(new Event('offline')); window.dispatchEvent(new Event('online'))")
        await page.get_by_text('Jam connected',exact=True).wait_for(timeout=12000)
        after = [c for c in seen if c['action']=='state']
        assert len(after) > len(snapshots)
        assert after[-1].get('rideGuest') == snapshots[0].get('rideGuest')
        assert len([c for c in seen if c['action']=='queue'])==1
        await page.evaluate('window.scrollTo(0, document.body.scrollHeight)')
        await page.screenshot(path=str(ART_DIR/f'{color}-requested.png'))
        assert not errors, errors
        # Verify narrow layout, reduced-motion choice and keyboard focus retain usability.
        await page.set_viewport_size({'width':320,'height':700}); assert await page.evaluate('document.documentElement.scrollWidth === window.innerWidth')
        await page.locator('#query').focus(); assert await page.locator('#query').evaluate('(el) => el === document.activeElement')
        assert await page.evaluate('matchMedia("(prefers-reduced-motion: reduce)").matches')
        assert (await http(f'/revoke/{room}', 'DELETE', owner))[0]==204
        await page.get_by_text('This ride link has ended.',exact=False).first.wait_for(timeout=10000)
        assert await page.locator('#query').is_disabled()
        await browser.close()
    try:
        await host_task
    except websockets.exceptions.ConnectionClosedError as e:
        assert e.code == 4003, e
    print(f'Browser {color}, shared={shared}: real relay page, no app, search+queue acknowledgment, duplicate prevention, focus, narrow width, revocation PASS')


async def main():
    status, body, _ = await http('/health')
    health = json.loads(body)
    assert status==200 and health['status']=='ok'
    assert health['capabilities']['carJamVersion']==1 and health['capabilities']['carJamMaxGuests']==5
    assert health['capabilities']['bridgeVersion']==1 and health['capabilities']['advertisePage']==1
    if os.environ.get('CAR_JAM_SKIP_PROTOCOL') != '1':
        await protocol_test()
    await browser_test(shared=True,color='dark')
    await browser_test(shared=False,color='light')

asyncio.run(main())
