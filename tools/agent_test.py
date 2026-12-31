#!/usr/bin/env python3
"""Run tasks on a connected phone with a debug build, without touching its screen.

tools/agent_test.py "<task>" [--limit 60] [--yes | --no] [--model name] [--screen] [--spoken] [--calls]
"""
import argparse
import shlex
import subprocess
import threading
import time

APP = "com.sharmadhiraj.giko"
said = []


def shell(command):
    return subprocess.run(["adb", "shell", command], capture_output=True, text=True).stdout


def send(**extras):
    words = " ".join(f"--es {key} {shlex.quote(value)}" for key, value in extras.items() if value)
    shell(f"am broadcast -n {APP}/.TestReceiver {words}")


def run(task, limit, answer, model=None, screen="off", spoken="off", show_calls=False):
    """Prints every step with its time. Returns (outcome, seconds, questions). What it says aloud is kept in said."""
    send(do="stop")
    time.sleep(0.5)
    send(do="clear")
    time.sleep(0.5)
    shell("logcat -c")
    log = subprocess.Popen(["adb", "logcat", "-v", "raw", "-s", "GikoTest:" + ("D" if show_calls else "I")], stdout=subprocess.PIPE, text=True)
    started = time.time()
    timer = threading.Timer(limit, log.kill)
    timer.start()
    questions = []
    said.clear()
    is_over = False
    outcome = "no answer in time"
    send(do="start", task=task, model=model, screen=screen, spoken=spoken)
    for line in log.stdout:
        line = line.strip()
        if not line or line.startswith("-----"):
            continue
        print(f"  {time.time() - started:5.1f}s {line[:600]}", flush=True)
        if line.startswith("SAID"):
            said.append(line.removeprefix("SAID "))
            if is_over and said[-1] in outcome:
                break
        if line.startswith("QUESTION"):
            questions.append(line)
            if answer is None:
                break
            time.sleep(1)
            send(do="answer", text=answer)
        if line.startswith("OUTCOME"):
            outcome = line.removeprefix("OUTCOME ")
            is_over = True
            if spoken == "off":
                break
    log.kill()
    timer.cancel()
    return outcome, time.time() - started, questions


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("task")
    parser.add_argument("--limit", type=int, default=60)
    parser.add_argument("--yes", action="store_const", const="yes", dest="answer")
    parser.add_argument("--no", action="store_const", const="no", dest="answer")
    parser.add_argument("--model")
    parser.add_argument("--screen", action="store_const", const="on", default="off", help="work on the phone's own screen")
    parser.add_argument("--calls", action="store_true", help="also show what the AI asked for")
    parser.add_argument("--spoken", action="store_const", const="on", default="off", help="as if the task was given by voice")
    options = parser.parse_args()
    result, seconds, _ = run(options.task, options.limit, options.answer, options.model, options.screen, options.spoken, options.calls)
    print(f"RESULT after {seconds:.0f}s: {result}")
