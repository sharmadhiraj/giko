#!/usr/bin/env python3
"""Checks the helper on a connected phone: Chrome, a normal app, hand-over, and work with the phone's screen off."""
import functools
import http.server
import json
import pathlib
import re
import subprocess
import sys
import threading
import time

import helper

PAGE_PORT = 8098
failures = []
screen_size = []


def check(name, passed, detail=""):
    print(("ok    " if passed else "FAIL  ") + name + ("" if passed else f"\n{detail}"))
    if not passed:
        failures.append(name)


def ask(cmd, **fields):
    started = time.time()
    reply, data = helper.send(cmd, **fields)
    print(f"      {cmd} {time.time() - started:.2f}s")
    return data or (reply["text"] if reply["ok"] else "REFUSED " + reply["text"])


def element(screen, pattern):
    for line in screen.splitlines():
        if found := re.match(r"\[(\d+)\] " + pattern, line):
            return int(found[1])
    raise SystemExit(f"FAIL  no element like {pattern} in:\n{screen}")


def read_until(text, screen, tries=6):
    for _ in range(tries):
        if text in screen:
            break
        time.sleep(0.5)
        screen = ask("read")
    return screen


def serve_test_page():
    quiet = type("Quiet", (http.server.SimpleHTTPRequestHandler,), {"log_message": lambda *_: None})
    folder = str(pathlib.Path(__file__).parent / "testpage")
    server = http.server.ThreadingHTTPServer(("127.0.0.1", PAGE_PORT), functools.partial(quiet, directory=folder))
    threading.Thread(target=server.serve_forever, daemon=True).start()
    helper.adb("reverse", f"tcp:{PAGE_PORT}", f"tcp:{PAGE_PORT}")


def main_focus():
    dump = helper.adb("shell", "dumpsys window displays")
    return re.search(r"Display: mDisplayId=0.*?mCurrentFocus=(\S.*?)\n", dump, re.S).group(1)


def test_chrome():
    screen = read_until("Full name", ask("link", uri=f"http://127.0.0.1:{PAGE_PORT}/index.html"))
    check("chrome: page read", 'field "Full name" (empty)' in screen, screen)
    check("chrome: label not repeated", 'text "Full name"' not in screen, screen)
    screen = ask("type", id=element(screen, 'field "Full name'), text="धीरज शर्मा")
    screen = ask("type", id=element(screen, 'field "City'), text="Kathmandu")
    screen = ask("tap", id=element(screen, 'checkbox "Gift wrap'))
    refused = ask("type", id=element(screen, 'field "Account password'), text="secret")
    check("chrome: password refused", refused.startswith("REFUSED"), refused)
    refused = ask("type", id=element(screen, 'heading "Parcel'), text="secret")
    check("chrome: typing outside a field refused", refused.startswith("REFUSED"), refused)
    screen = ask("tap", id=element(screen, 'button "Check details'))
    check("chrome: form filled", "Checked: धीरज शर्मा, Kathmandu, gift true" in screen, screen)
    check("chrome: password still empty", "(password, empty)" in screen, screen)
    picture = ask("picture", height=1200)
    pathlib.Path("/tmp/giko.jpg").write_bytes(picture)
    check("chrome: picture", picture[:2] == b"\xff\xd8" and len(picture) > 8000, len(picture))
    for _ in range(4):
        if "Send order" in screen:
            break
        screen = ask("scroll", direction="down")
    screen = ask("tap", id=element(screen, 'button "Send order'))
    check("chrome: scrolled and tapped", "Order sent" in screen, screen)


def test_native_app():
    screen = read_until("list", ask("launch", component="com.android.settings/.Settings"))
    check("settings: read", "App: com.android.settings" in screen, screen)
    icon = json.loads(ask("element", id=element(screen, '.*"Search'), label=""))
    spot = json.loads(ask("spot", x=icon["x"] * 1000 // screen_size[0], y=icon["y"] * 1000 // screen_size[1]))
    check("settings: knows what is at a spot", spot["label"] == icon["label"], (icon, spot))
    screen = ask("tap", id=element(screen, '.*"Search'))
    screen = read_until("field", screen)
    screen = ask("type", id=element(screen, "(search )?field"), text="भाषा")
    check("settings: hindi typed", "भाषा" in screen, screen)
    screen = ask("press", key="back")
    check("settings: back", "भाषा" not in screen or "App:" in screen, screen)


def test_hand_over():
    before = main_focus()
    shown = ask("show")
    time.sleep(1.5)
    check("hand over: app on the main screen", "settings" in main_focus(), f"{shown} {main_focus()}")
    screen = ask("hide")
    check("hand over: app back on the hidden screen", "com.android.settings" in screen, screen)
    check("hand over: main screen as before", main_focus() == before, f"{before} / {main_focus()}")


def wakefulness():
    return re.search(r"mWakefulness=(\w+)", helper.adb("shell", "dumpsys power"))[1]


def test_screen_off():
    helper.adb("shell", "input", "keyevent", "223")
    time.sleep(2)
    check("screen off: phone sleeps", wakefulness() != "Awake")
    screen = read_until("City", ask("link", uri=f"http://127.0.0.1:{PAGE_PORT}/index.html?off"))
    screen = ask("type", id=element(screen, 'field "City'), text="Pokhara")
    check("screen off: still works", 'field "City" = "Pokhara"' in screen, screen)
    ask("close")
    time.sleep(1.5)
    check("screen off: phone sleeps again afterwards", wakefulness() != "Awake")


tests = {"chrome": test_chrome, "native": test_native_app, "handover": test_hand_over, "screenoff": test_screen_off}
if __name__ == "__main__":
    print(helper.start())
    serve_test_page()
    screen_size[:] = map(int, ask("open", bridge=helper.bridge_browser()).split("x"))
    try:
        for name in sys.argv[1:] or tests:
            tests[name]()
    finally:
        ask("close")
    print(f"{len(failures)} failed: {failures}" if failures else "All passed")
    sys.exit(bool(failures))
