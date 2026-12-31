# How Giko works

1. **Pair once.** Giko pairs with the phone's own Wireless debugging, the switch Android has for developers. No computer or cable.
2. **Start a helper.** Over that connection it starts a small process with the rights of the `adb` shell. That is what lets it use other apps
   without root, Shizuku or an accessibility service.
3. **Open the app.** The helper opens it on a second, hidden display, so you can keep using the phone. Or on your own screen, if you want to watch.
4. **Read the screen.** Buttons, fields and texts become a short list of text lines. Pages in Chrome are read directly. A picture is only used when
   text is not enough.
5. **Ask the AI for the next step.** It answers with a tool to use, such as tap, type or scroll. Giko checks the step, does it, and reads the screen
   again, until the task is done.
6. **Remember.** Steps that worked are kept on the phone, so a similar task gets faster. A step that stopped working is replaced.

"Hey Giko" is recognised on the phone itself by a small model, only while the phone is unlocked. The words after it go through the phone's own
speech recognition.

What protects you on the way: [Security](security.md). The code map is in [CLAUDE.md](../CLAUDE.md).
