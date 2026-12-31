# Giko

Say or type a task, and your Android phone does it: it opens your real apps, taps, types and reads, then tells you the result.

- **In the background or on your screen.** It works on a hidden screen while you keep using the phone, or in the real apps in front of you.
- **Talk or type.** Ask by voice and it answers aloud. Type and it stays silent. A small button stays on top of every app.
- **Hands-free.** Say "Hey Giko", give the task, and answer its questions by voice. Off until you turn it on in the settings.
- **Your own AI.** OpenAI, Claude, Gemini, OpenRouter, or any OpenAI-compatible server, also one at home. The key stays encrypted on the phone.
- **Learns.** Steps that worked are remembered on the phone, so similar tasks get faster. A step that stopped working is replaced.
- **Asks first.** Sending, paying, booking and deleting need your yes. Passwords are always yours to type.
- **Easy setup.** No root, no computer, no other app, no accessibility service.

## Install

Needs Android 13 or newer.

1. Install the APK.
2. Follow the one-time setup: the app opens the phone's Wireless debugging page, and you type the pairing code into its notification.
3. Choose your AI and paste your key.

Things to try: "How long is the drive from Kathmandu to Pokhara?", "Turn on dark mode", "How much storage is free?"

## How it works

The app pairs with the phone's own Wireless debugging and starts a small helper with the rights of the `adb` shell. The helper opens apps on a
second, hidden display, reads them as text and sends touches there. The AI only sees that text, or a picture when text is not enough, and
picks the next step.

## Good to know

- Your task and the screens it works on are sent to the AI you chose, and to nobody else.
- Small, cheap models are quick but make more mistakes. Check the result when it matters.
- "Hey Giko" is recognised on the phone itself, only while it is unlocked. The words after it go through the phone's own speech recognition.
- Xiaomi, Oppo, Realme and OnePlus phones may need one more developer switch. Giko tells you which one.
- Needs a 64-bit phone.
- Setup needs Wi-Fi. Without Wi-Fi later on, web pages are read from pictures, which is slower.
- Some apps, such as banks, block screens like this one. The agent hands those over to you.
- It is not on Google Play, which does not allow apps that work in other apps on their own.

## Build

```sh
./gradlew assembleDebug
```

Tests: `./gradlew testDebugUnitTest`, and on a connected phone with a debug build `tools/device_test.py` and `tools/loop_test.py`.

## Credits

[libadb-android](https://github.com/MuntashirAkon/libadb-android) (GPL-3.0-or-later or Apache-2.0) and [Conscrypt](https://github.com/google/conscrypt)
(Apache-2.0) do the pairing, with [spake2-java](https://github.com/MuntashirAkon/spake2-java) (LGPL-3.0). [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx)
(Apache-2.0) and its small keyword model listen for the name. The code of this app is under the [MIT licence](LICENSE).

---

Built by [Dhiraj Sharma](https://sharmadhiraj.com/), a software engineer building mobile apps, APIs and AI agents. Let's connect on
[LinkedIn](https://www.linkedin.com/in/dhiraj-sharma-84b7ba138/).
