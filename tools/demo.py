"""Records a demo on a connected phone with the AI saved in the app: tools/demo.py dinner|ride demo.mp4 (tools/demo/build.sh first)"""
import subprocess
import sys
import threading
import time

import agent_test
import helper

TASKS = {
    "dinner": "I'm cooking carbonara tonight. Order what I need from FreshBasket",
    "ride": "Maya just landed. Check the drive from Patan to Kathmandu airport and tell her in Chats how long I will take",
}
VIDEO = "/sdcard/giko.mp4"
READING_SECONDS = 1.8
shell = agent_test.shell
send = agent_test.send


def send_slowly(**extras):
    """A question stays on the screen long enough to read it."""
    if extras.get("do") == "answer":
        time.sleep(READING_SECONDS)
    send(**extras)


def main():
    name, out = sys.argv[1:]
    agent_test.send = send_slowly
    send(do="clear")
    shell(f"am force-stop com.example.demo; am force-stop com.google.android.apps.maps; am start -W -n {helper.APP}/.MainActivity; sleep 3")
    recorder = threading.Thread(target=shell, args=(f"screenrecord --time-limit 90 --bit-rate 16000000 {VIDEO}",))
    recorder.start()
    time.sleep(1.2)
    print(agent_test.run(TASKS[name], 70, "yes", screen="on"))
    time.sleep(3.5)
    shell("pkill -2 screenrecord")
    recorder.join()
    subprocess.run(["adb", "pull", "-q", VIDEO, out], check=False)
    shell(f"rm {VIDEO}")


if __name__ == "__main__":
    main()
