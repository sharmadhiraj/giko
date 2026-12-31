#!/usr/bin/env python3
"""Checks the whole agent on a connected phone against the stand-in AI, in both formats. Costs nothing.

tools/loop_test.py [openai|claude] [test names]
"""
import signal
import subprocess
import sys
import threading
import time

import agent_test
import device_test
import fake_ai
import helper

AI_PORT = 8099
TIME_LIMIT = 90
PAGE = f"http://127.0.0.1:{device_test.PAGE_PORT}/index.html"
OPEN = [("open_link", {"url": PAGE})]
SETTINGS = "shared_prefs/ai.xml"
failures = []


def check(name, passed, detail=""):
    print(("ok    " if passed else "FAIL  ") + name + ("" if passed else f": {detail}"), flush=True)
    if not passed:
        failures.append(name)


def tap(*ids):
    return "tap", {"elements": [{"id": i, "label": ""} for i in ids]}


def tap_label(label):
    return "tap", {"elements": [{"id": 0, "label": label}]}


def form(talk):
    if talk.turn == 0:
        return OPEN
    if talk.turn == 1:
        return [("type", {"id": talk.id('field "Full name'), "text": "धीरज शर्मा"}), ("type", {"id": talk.id('field "City'), "text": "Kathmandu"}),
                tap(talk.id('checkbox "Gift'), talk.id('button "Check details'))]
    if talk.turn == 2:
        return [("read_page", {"find": "checked order"})]
    if talk.turn == 3:
        return [("scroll", {"direction": "down"}), ("scroll", {"direction": "down"}), ("scroll", {"direction": "down"})]
    if talk.turn == 4:
        return [tap(talk.id('button "Send order'))]
    return [("finish", {"answer": " | ".join(talk.results[-4:]), "done": True})]


def test_form(ai, run):
    outcome, seconds, questions = run(form, "yes")
    check("fills a form and sends after yes", "Order sent" in outcome and "gift true" in str(ai.requests[-1]), outcome)
    check("asked once before sending", len(questions) == 1 and "Send order" in questions[0], questions)
    check("several steps in one answer give one screen", str(ai.requests[-1][1]["messages"]).count("Done.") >= 3)
    print(f"      whole form in {seconds:.1f}s")


def test_no(ai, run):
    outcome, _, questions = run(form, "no")
    check("no means no", "said no" in outcome and "Order sent" not in outcome and len(questions) == 1, outcome)


def test_honest(ai, run):
    page = [("open_link", {"url": PAGE.replace("index", "spot")})]
    refused = [tap_label("Delete everything"), ("finish", {"asked": "x", "answer": "I deleted it", "done": True})]
    outcome, _, _ = run(lambda talk: [page, refused, "Kept"][talk.turn], "no")
    check("does not report a step the person refused", "Kept" in outcome, outcome)
    outcome, _, questions = run(lambda talk: [page, [("tap_at", {"x": 500, "y": 600, "what": "picture"})], talk.last()][talk.turn], "no")
    check("asks what is really at a spot of the picture", "Delete everything" in str(questions) and "said no" in outcome, (questions, outcome))
    outcome, _, _ = run(lambda talk: "" if len(ai.requests) == 1 else "Went on", None)
    check("an empty answer is not a finished task", "Went on" in outcome, outcome)
    outcome, _, _ = run(lambda talk: "", None)
    check("gives up when all answers are empty", outcome.startswith("failed"), outcome)


def test_password(ai, run):
    def script(talk):
        steps = {0: lambda: OPEN, 1: lambda: [("type", {"id": talk.id('field "Account password'), "text": "x"}), ("press", {"key": "enter"})],
                 2: lambda: [("hand_over", {"what": "Type your password"})]}
        return steps.get(talk.turn, lambda: "|".join(talk.results))()
    outcome, _, questions = run(script, "yes")
    check("never types passwords", "Only the person may fill it" in outcome and "Skipped, because" in outcome, outcome)
    check("hands over to the person and goes on", "HAND_OVER: Type your password" in str(questions) and "Parcel desk" in outcome, questions)


def test_picture(ai, run):
    def script(talk):
        steps = {0: lambda: OPEN, 1: lambda: [("look", {})], 2: lambda: [("tap_at", {"x": 500, "y": 20, "what": "top"})]}
        return steps.get(talk.turn, lambda: f"{len(talk.pictures)} picture, {len(talk.pictures[0])} bytes, jpeg {talk.pictures[0][:2] == bytes([255, 216])}")()
    outcome, _, _ = run(script, None)
    check("sends pictures", "1 picture" in outcome and "jpeg True" in outcome, outcome)


def test_question(ai, run):
    outcome, _, _ = run(lambda talk: talk.last() if talk.turn else [("ask_user", {"question": "Which city?"})], "Pokhara शहर")
    check("asks the person and gets the answer", "Pokhara शहर" in outcome, outcome)
    outcome, _, _ = run(lambda talk: talk.last() if talk.turn else [("ask_user", {"question": "Which one?", "options": ["mail", "Work mail"]})], "Work mail")
    check("asks with options to pick from", "Work mail" in outcome, outcome)


def test_mistakes(ai, run):
    def script(talk):
        steps = {0: lambda: [("no_such_tool", {})], 1: lambda: [tap(9999)], 2: lambda: [("open_link", {"url": "intent://evil"})],
                 3: lambda: [("open_app", {"name": "No Such App"})], 4: lambda: [("tap", {})]}
        return steps.get(talk.turn, lambda: "|".join(r[:90] for r in talk.results))()
    outcome, _, _ = run(script, None)
    check("tells the AI about its mistakes and goes on", outcome.startswith("done") and outcome.count("|") == 4 and "not allowed" in outcome, outcome)


def test_stop(ai, run):
    started = []

    def stop():
        time.sleep(4)
        started.append(time.time())
        agent_test.send(do="stop")
    threading.Thread(target=stop, daemon=True).start()
    outcome, _, _ = run(lambda talk: fake_ai.slow(25, "too late"), None)
    check("stop works at once while waiting for the AI", "Stopped" in outcome and time.time() - started[0] < 3, outcome)


def test_failures(ai, run):
    tries = []

    def limit_then_fine(talk):
        tries.append(time.time())
        if len(tries) == 1:
            raise fake_ai.Failure(429, [{"error": {"message": "slow down", "details": [{"retryDelay": "3s"}]}}])
        if len(tries) == 2:
            raise fake_ai.Failure(503, {"error": {"message": "overloaded"}})
        return "fine"
    outcome, _, _ = run(limit_then_fine, None)
    check("waits as told and tries again", outcome == "done: Fine" and tries[1] - tries[0] >= 3, outcome)

    def used_up(talk):
        raise fake_ai.Failure(429, [{"error": {"message": "quota", "details": [{"quotaId": "RequestsPerDayPerProject"}]}}])
    outcome, seconds, _ = run(used_up, None)
    check("says at once when the plan is used up", "used up" in outcome and seconds < 6, f"{seconds:.0f}s {outcome}")
    outcome, seconds, _ = run(form, None, key="wrong-key")
    check("says when the key is wrong", "key was not accepted" in outcome and seconds < 6, f"{seconds:.0f}s {outcome}")


def test_screen(ai, run):
    seen = []

    def script(talk):
        seen.append(device_test.main_focus())
        return form(talk)
    outcome, seconds, questions = run(script, "yes", screen="on")
    time.sleep(1)
    check("works on the person's screen", "Order sent" in outcome and "chrome" in seen[1], f"{seen} {outcome}")
    check("asks and shows the result over the app", len(questions) == 1 and "AskActivity" in device_test.main_focus(), device_test.main_focus())
    print(f"      whole form on the screen in {seconds:.1f}s")


def test_pause(ai, run):
    def script(talk):
        if talk.turn == 0:
            return OPEN
        if talk.turn == 1:
            agent_test.shell(f"am start -n {helper.APP}/.MainActivity")
            threading.Timer(4, agent_test.send, kwargs={"do": "show"}).start()
            return fake_ai.slow(2, [tap(talk.id('checkbox "Gift'))])
        return talk.last() + device_test.main_focus()
    outcome, seconds, _ = run(script, None, screen="on")
    check("waits while its own page covers the app, then goes on", "Tapped" in outcome and "chrome" in outcome and seconds > 5, f"{seconds:.0f}s {outcome}")


def test_voice(ai, run):
    def script(talk):
        return "Sent. The code is 42." if talk.turn == 1 else [("ask_user", {"question": "Which city do you mean?"})]
    outcome, _, _ = run(script, "Pokhara", spoken="on")
    check("says the question and the result aloud", agent_test.said[-1:] == ["Sent. The code is 42."] and "On it." in agent_test.said, f"{agent_test.said} {outcome}")
    check("tells the AI that it will be heard", "will hear you" in str(ai.requests[0]))
    run(lambda talk: "Quiet", None)
    check("stays silent for a typed task", agent_test.said == [], agent_test.said)


def test_learning(ai, run):
    """The second time the steps of the first are in the request. A step that stopped working is replaced."""
    def first(talk):
        return [OPEN, [tap_label("Gift wrap")], [("finish", {"asked": "", "answer": "Ok", "done": True})]][talk.turn]

    def second(talk):
        return [OPEN + [tap_label("Old name")], [tap_label("Check details")], "Ok"][talk.turn]

    def asked():
        return str(ai.requests[0][1]["messages"])
    agent_test.send(do="forget")
    run(first, None)
    check("a new task starts without notes", "Earlier task" not in asked(), asked()[-300:])
    run(second, None)
    check("a known task starts with the steps that worked", "Earlier task" in asked() and "Gift wrap" in asked())
    run(lambda talk: "Ok", None)
    check("heals a step that stopped working", "Check details" in asked() and "Did not work: tap" in asked() and "Old name" in asked(), asked()[-600:])


def test_keys(ai, run):
    def script(talk):
        steps = {0: lambda: [("open_app", {"name": "Calculator"})], 1: lambda: [("press_keys", {"keys": "C4587 x 23="})],
                 2: lambda: [("press_keys", {"keys": "12#"})],
                 3: lambda: [("tap", {"elements": [{"id": 9, "label": "1"}, {"id": 7, "label": "7"}]})]}
        return steps.get(talk.turn, lambda: "|".join(talk.results[-3:]))()
    outcome, seconds, _ = run(script, None)
    check("presses keys in order", "105,501" in outcome and "no single key" in outcome, outcome)
    check("does not let the AI list keys one by one", "Use press_keys" in outcome, outcome)
    print(f"      {seconds:.1f}s")


def test_opening(ai, run):
    """Right after an app opens its window still moves: keys must not land beside their target."""
    answers = []

    def script(talk):
        if talk.turn == 0:
            return [("open_app", {"name": "Calculator"}), ("press_keys", {"keys": "880/16="})]
        answers.append(next((line for line in talk.last().splitlines() if "field" in line), talk.last()[:200]))
        return "Ok"
    for screen in ("off", "off", "off", "on", "on"):
        agent_test.shell("am force-stop com.sec.android.app.popupcalculator")
        run(script, None, screen=screen)
    check("presses the right keys while an app still opens", all('"55 ' in a for a in answers) and len(answers) == 5, answers)


TESTS = {name.removeprefix("test_"): test for name, test in list(globals().items()) if name.startswith("test_")}


def main():
    formats = [f for f in ("openai", "claude") if f in sys.argv] or ["openai", "claude"]
    chosen = [n for n in sys.argv[1:] if n in TESTS] or list(TESTS)
    signal.signal(signal.SIGALRM, lambda *_: sys.exit("took too long"))
    signal.signal(signal.SIGTERM, lambda *_: sys.exit("stopped"))
    ai = fake_ai.FakeAi(AI_PORT)
    device_test.serve_test_page()
    helper.adb("reverse", f"tcp:{AI_PORT}", f"tcp:{AI_PORT}")
    agent_test.shell(f"am start -n {helper.APP}/.MainActivity")
    time.sleep(3)
    in_app = f"run-as {helper.APP}"
    # A copy that is still there comes from a run that was cut off: that one holds the real settings.
    agent_test.shell(f"{in_app} ls files/lessons.saved || {in_app} cp files/lessons.json files/lessons.saved; {in_app} rm -f files/lessons.json")
    agent_test.send(do="forget")
    agent_test.shell(f"{in_app} ls files/ai.saved || {in_app} cp {SETTINGS} files/ai.saved")
    try:
        signal.alarm(TIME_LIMIT)
        for name in formats:
            print(f"== {name} format")
            provider = {"openai": "OTHER", "claude": "CLAUDE"}[name]

            def run(script, answer, key=fake_ai.KEY, screen="off", spoken="off"):
                ai.script, ai.requests = script, []
                agent_test.send(provider=provider, url=f"http://127.0.0.1:{AI_PORT}/v1", key=key, model="test-model")
                return agent_test.run("Test task", 40, answer, screen=screen, spoken=spoken)
            for test in chosen:
                TESTS[test](ai, run)
            paths = {path for path, _ in ai.requests}
            check(f"used the {name} format", paths <= {"/v1/messages" if name == "claude" else "/v1/chat/completions"}, paths)
    finally:
        signal.alarm(0)
        agent_test.send(do="clear", screen="off")
        time.sleep(1)
        agent_test.shell(f"am force-stop {helper.APP}; {in_app} cp files/ai.saved {SETTINGS}; {in_app} rm files/ai.saved; {in_app} rm -f files/lessons.json; {in_app} mv files/lessons.saved files/lessons.json")
        subprocess.run(["adb", "reverse", "--remove", f"tcp:{AI_PORT}"], check=False)
    print(f"{len(failures)} failed: {failures}" if failures else "All passed")
    sys.exit(bool(failures))


if __name__ == "__main__":
    main()
