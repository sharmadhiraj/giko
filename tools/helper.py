#!/usr/bin/env python3
"""Talk to the helper from a computer over USB, without the app. For development only.

tools/helper.py start            install the debug APK and start the helper
tools/helper.py <cmd> [k=v ...]  send one command, for example: tap id=12
"""
import json
import pathlib
import socket
import struct
import subprocess
import sys
import threading
import time

PORT = 47110
TOKEN = "development"
APP = "com.sharmadhiraj.giko"
APK = pathlib.Path(__file__).parent.parent / "app/build/outputs/apk/debug/app-debug.apk"


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True, check=True).stdout.strip()


def send(cmd, **fields):
    with socket.create_connection(("127.0.0.1", PORT), timeout=40) as link:
        body = json.dumps({"cmd": cmd, "token": TOKEN, **fields}).encode()
        link.sendall(struct.pack(">I", len(body)) + body)
        stream = link.makefile("rb")
        head = json.loads(stream.read(struct.unpack(">I", stream.read(4))[0]))
        return head, stream.read(struct.unpack(">I", stream.read(4))[0])


def pipe(source, target):
    try:
        while data := source.recv(65536):
            target.sendall(data)
    except OSError:
        pass
    finally:
        source.close()
        target.close()


def bridge_browser():
    """Stands in for the app's BrowserBridge: phone port 47111 leads to Chrome's debugging channel."""
    adb("forward", "tcp:9222", "localabstract:chrome_devtools_remote")
    adb("reverse", "tcp:47111", "tcp:47111")
    server = socket.create_server(("127.0.0.1", 47111))

    def serve():
        while True:
            phone, _ = server.accept()
            line = b""
            while not line.endswith(b"\n") and (byte := phone.recv(1)):
                line += byte
            if line.split()[:1] != [TOKEN.encode()]:
                phone.close()
                continue
            chrome = socket.create_connection(("127.0.0.1", 9222))
            threading.Thread(target=pipe, args=(phone, chrome), daemon=True).start()
            threading.Thread(target=pipe, args=(chrome, phone), daemon=True).start()

    threading.Thread(target=serve, daemon=True).start()
    return 47111


def start():
    adb("install", "-r", str(APK))
    apk = adb("shell", "pm", "path", APP).splitlines()[0].removeprefix("package:")
    adb("shell", f"kill $(pidof giko_helper) 2>/dev/null; TOKEN={TOKEN} CLASSPATH={apk} setsid app_process /system/bin "
        f"--nice-name=giko_helper {APP}.helper.HelperMain {PORT} dev >/data/local/tmp/giko.log 2>&1 &")
    adb("forward", f"tcp:{PORT}", f"tcp:{PORT}")
    for _ in range(40):
        try:
            return send("ping")[0]
        except (OSError, struct.error):
            time.sleep(0.25)
    raise SystemExit("Helper did not start:\n" + adb("shell", "cat", "/data/local/tmp/giko.log"))


if __name__ == "__main__":
    command, *pairs = sys.argv[1:] or ["ping"]
    if command == "start":
        print(start())
    else:
        values = {}
        for pair in pairs:
            key, value = pair.split("=", 1)
            values[key] = int(value) if value.isdigit() and key in ("id", "height") else value
        reply, data = send(command, **values)
        if data:
            open("/tmp/giko.jpg", "wb").write(data)
            print(len(data), "bytes in /tmp/giko.jpg")
        print(("" if reply["ok"] else "FAILED: ") + reply["text"] if "text" in reply else reply)
