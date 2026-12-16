#!/usr/bin/env python3
# Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
# SPDX-License-Identifier: AGPL-3.0-or-later
"""A burst of frames of one running show, for what lives only in motion (a snap, a jolt): stills cannot show it, as
the notstrom app does not take `?t=` from the address and a stopped show plays no notes.

Opens [url] of the built notstrom app with app-shot's own pieces (its server, its Chrome, the GPU lock, the lowest
priority; app_shot.py stays as it is), presses "Start the show", waits [wait] seconds, then keeps every frame Chrome's
screencast sends for [seconds] seconds, as <out>/f-<nnn>-<ms>.jpg (ms since the first frame), and a contact sheet.
Usage: burst.py <absolute out dir> <wait s> <seconds> '<query, e.g. seed=7&cam=..&at=..>'
With BURST_DUMP=<a JavaScript expression> in the environment, its value at the end (as JSON) goes to <out>/dump.json:
for a debugging build that gathers numbers in the page, frame by frame.
"""
import base64
import json
import os
import subprocess
import sys
import time
import urllib.request

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "..", "..", "console", "tools", "app-shot"))

import app_shot  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
SERVE = os.path.join(ROOT, ".build-claude", "apps", "notstrom", "dist", "js", "productionExecutable")
PROFILE = os.path.join(ROOT, "tmp", "liveact-shots", "chrome")
START = "[...document.querySelectorAll('button')].find(e => e.textContent.trim() === 'Start the show').click()"


def main():
    out, wait, seconds, query = sys.argv[1], float(sys.argv[2]), float(sys.argv[3]), sys.argv[4]

    # the whole burst under the machine-wide GPU lock, as app-shot takes it
    if os.environ.get("APP_SHOT_GPU_LOCKED") != "1":
        os.execv(app_shot.GPU_LOCK, [app_shot.GPU_LOCK, "env", "APP_SHOT_GPU_LOCKED=1", sys.executable, *sys.argv])

    os.makedirs(out, exist_ok=True)
    plan = {"width": 1280, "height": 720, "port": 9341, "profile": PROFILE, "webgl": "gpu"}
    server = app_shot.serve(SERVE, 18741)
    env = dict(os.environ)
    env.pop("DISPLAY", None)
    chrome = subprocess.Popen(app_shot.chrome_command(plan), stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
                              start_new_session=True, env=env)
    print("burst: please leave the browser alone until done", flush=True)

    try:
        page = None

        for _ in range(100):
            try:
                targets = json.load(urllib.request.urlopen("http://127.0.0.1:9341/json"))
                page = next(t for t in targets if t["type"] == "page")
                break
            except Exception:
                time.sleep(0.2)

        if page is None:
            sys.exit("burst: Chrome did not answer on its DevTools port")

        ws = app_shot.DevToolsSocket(page["webSocketDebuggerUrl"])
        ids = iter(range(1, 10**6))

        frames, first, until = [], None, 0.0

        def keep(msg):
            # a frame of the screencast: acked at once (Chrome sends no more until it is), and kept while recording
            nonlocal first

            p = msg["params"]
            ws.send(json.dumps({"id": next(ids), "method": "Page.screencastFrameAck",
                                "params": {"sessionId": p["sessionId"]}}))
            stamp = p["metadata"].get("timestamp", time.time())
            first = stamp if first is None else first
            name = os.path.join(out, f"f-{len(frames):03d}-{round((stamp - first) * 1000):05d}.jpg")

            with open(name, "wb") as f:
                f.write(base64.b64decode(p["data"]))

            frames.append(name)

        def call(method, **params):
            i = next(ids)
            ws.send(json.dumps({"id": i, "method": method, "params": params}))

            while True:
                msg = json.loads(ws.recv())

                if msg.get("id") == i:
                    return msg.get("result", msg.get("error"))

                # a frame may come before the answer that started the screencast: never left unacked
                if msg.get("method") == "Page.screencastFrame":
                    keep(msg)

        call("Emulation.setFocusEmulationEnabled", enabled=True)
        call("Emulation.setDeviceMetricsOverride", width=1280, height=720, deviceScaleFactor=1, mobile=False)
        call("Page.navigate", url=f"http://127.0.0.1:18741/?notest&quality=high&nohud&opening=off&{query}")
        time.sleep(5)
        call("Runtime.evaluate", expression=START)
        time.sleep(wait)
        until = time.time() + seconds
        call("Page.startScreencast", format="jpeg", quality=85, everyNthFrame=1)

        while time.time() < until:
            msg = json.loads(ws.recv())

            if msg.get("method") == "Page.screencastFrame":
                keep(msg)

        ws.send(json.dumps({"id": next(ids), "method": "Page.stopScreencast", "params": {}}))
        print(f"burst: {len(frames)} frames in {out}", flush=True)

        # what a debugging build gathered in the page while the burst ran: BURST_DUMP names a JavaScript expression,
        # its value (as JSON) goes to <out>/dump.json
        dump = os.environ.get("BURST_DUMP")

        if dump:
            got = call("Runtime.evaluate", expression=f"JSON.stringify({dump})", returnByValue=True)

            if "exceptionDetails" in got or "result" not in got:
                print(f"burst: {dump} failed: {got.get('exceptionDetails', got)}", flush=True)

            with open(os.path.join(out, "dump.json"), "w") as f:
                f.write(got.get("result", {}).get("value") or "null")

            print(f"burst: {dump} in {os.path.join(out, 'dump.json')}", flush=True)
    finally:
        os.killpg(chrome.pid, 15)

        try:
            chrome.wait(timeout=10)
        except subprocess.TimeoutExpired:
            os.killpg(chrome.pid, 9)

        server.shutdown()
        print("burst: done, the browser is free again", flush=True)


if __name__ == "__main__":
    main()
