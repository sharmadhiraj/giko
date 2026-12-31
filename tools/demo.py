"""Records the demo of the README on a connected phone, with the scripted AI instead of a real one: tools/demo.py demo.mp4"""
import re
import subprocess
import sys
import threading
import time

import agent_test
import fake_ai
import helper
import loop_test

TASK = "Turn on dark mode, then split a bill of 4960 between 4 people"
ANSWER = "Dark mode is on. Each person pays 1,240."
VIDEO = "/sdcard/giko.mp4"
THINKING_SECONDS = 0.9
shell = agent_test.shell


def steps(talk):
    time.sleep(THINKING_SECONDS)
    if talk.turn == 0:
        return [("open_app", {"name": "Settings"})]
    if talk.turn == 1:
        return [loop_test.tap(talk.id('.*"Dark"'))]
    if talk.turn == 2:
        time.sleep(1)
        return [("open_app", {"name": "Calculator"})]
    if talk.turn == 3:
        return [("press_keys", {"keys": "4960/4="})]
    time.sleep(1.5)
    return ANSWER


def find(label):
    """The middle of an element on the screen, or None."""
    shell("uiautomator dump /sdcard/page.xml")
    page = shell("cat /sdcard/page.xml; rm /sdcard/page.xml")
    node = next((n for n in re.findall(r"<node[^>]*>", page) if label in n), None)
    if node is None:
        return None
    left, top, right, bottom = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node).groups())
    return f"{(left + right) // 2} {(top + bottom) // 2}"


def prepare():
    """Settings opens on the page where it was left, so its first page with the owner's name stays out of the video."""
    shell("cmd uimode night no; am force-stop com.sec.android.app.popupcalculator; am force-stop com.android.settings")
    shell("am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n com.android.settings/.Settings; sleep 1")
    for _ in range(5):
        shell("input swipe 360 1200 360 600 500; sleep 0.8")
        if place := find('text="Display"'):
            break
    shell(f"input tap {place}; sleep 1.5; input keyevent 3; am force-stop {helper.APP}; am start -W -n {helper.APP}/.MainActivity; sleep 6")


def record(ai, run):
    agent_test.send(provider="OTHER", url=f"http://127.0.0.1:{loop_test.AI_PORT}/v1", key=fake_ai.KEY, model="test-model", screen="on")
    ai.script, ai.requests = steps, []
    prepare()
    field = find("EditText")
    shell(f"input tap {field}; sleep 1.5; input text x")
    start = find('content-desc="Start"')
    shell("input keyevent 67")
    recorder = threading.Thread(target=shell, args=(f"screenrecord --time-limit 60 --bit-rate 12000000 {VIDEO}",))
    recorder.start()
    time.sleep(1.5)
    for word in TASK.split():
        shell(f"input text '{word}%s'")
    time.sleep(1)
    shell(f"input tap {start}")
    end = time.time() + 30
    while time.time() < end and "AskActivity" not in shell("dumpsys window | grep mCurrentFocus"):
        time.sleep(0.3)
    time.sleep(4)
    shell("pkill -2 screenrecord")
    recorder.join()
    print(ai.requests and ai.requests[-1][1]["messages"][-1])


def main():
    out = sys.argv[1]
    night = re.search(r"\w+$", shell("cmd uimode night").strip())[0]
    loop_test.TESTS["demo"] = record
    sys.argv = [sys.argv[0], "openai", "demo"]
    try:
        loop_test.main()
    finally:
        shell(f"cmd uimode night {night}")
        subprocess.run(["adb", "pull", "-q", VIDEO, out], check=False)
        shell(f"rm {VIDEO}")


if __name__ == "__main__":
    main()
