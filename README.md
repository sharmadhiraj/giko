# Giko: AI agent for Android

Say or type a task, and your Android phone does it: Giko opens your real apps, taps, types and reads, then tells you the result.
No root, no computer, no Shizuku, no accessibility service.

## Demo

One typed task, two apps: Giko turns on dark mode, then splits a bill in the calculator. (Waiting times are shortened.)

<img src="screenshots/demo.gif" width="300" alt="Giko turns on dark mode in the Android settings, then uses the calculator and shows the answer">

## Why

Apps are made for fingers: find the app, the page, the button. With an agent you say what you want, and it goes through the screens for you.
That helps most when:

- **Your hands are busy.** While you cook or carry something, say "Hey Giko" and ask. The answer is spoken.
- **You don't know where it is.** "Make the text bigger" needs no tour of the settings.
- **It takes more than one app.** One sentence, several apps, one answer.
- **Tapping is hard.** Speaking can be easier than small buttons.

Tasks it did on a Galaxy A06 with the small Gemini Flash-Lite model, each timed once:

| Say | Done in |
|---|---|
| "How long is the drive from Kathmandu to Pokhara?" | 14 s |
| "Turn on dark mode, then split a bill of 4960 between 4 people" | 16 s |
| "Make the text on my phone one step bigger" | 25 s |

## What it does

- **In the background or on your screen.** It works on a hidden screen while you keep using the phone, or in the real apps in front of you.
- **Talk or type.** Ask by voice and it answers aloud. Type and it stays silent. A small button stays on top of every app.
- **Hands-free.** Say "Hey Giko", give the task, and answer its questions by voice. Off until you turn it on in the settings.
- **Your own AI.** Gemini, OpenRouter, OpenAI, Claude, or any OpenAI-compatible server, also one at home.
- **Learns.** Steps that worked are remembered on the phone, so similar tasks get faster. A step that stopped working is replaced.
- **Asks first.** Sending, paying, booking and deleting need your yes. Passwords are always yours to type.

## Install

Needs Android 13 or newer on a 64-bit phone.

1. Install the APK ([build it](#build) yourself for now).
2. Follow the one-time setup: Giko opens the phone's Wireless debugging page, and you type the pairing code into its notification.
3. Choose your AI and paste a key. The app shows where to get one.

| AI | Cost |
|---|---|
| [Gemini](https://aistudio.google.com/apikey) | Free to start, no card. Limits per minute and day, and Google may use what is sent to improve its products |
| [OpenRouter](https://openrouter.ai/keys) | Models ending in `:free` cost nothing, up to a daily limit |
| [OpenAI](https://platform.openai.com/api-keys), [Claude](https://platform.claude.com/settings/keys) | Paid by use. Some of their plans include API credit |
| Your own server, such as Ollama | Free |

## How it works

Giko pairs with the phone's own Wireless debugging and starts a small helper with the rights of the `adb` shell. The helper opens apps on a
second, hidden display, reads them as text and sends touches there. The AI only sees that text, or a picture when text is not enough, and
picks the next step.

## Good to know

- Your task and the screens it works on are sent to the AI you chose, and to nobody else. The key stays encrypted on the phone.
- Small, cheap models are quick but make more mistakes. Check the result when it matters.
- "Hey Giko" is recognised on the phone itself, only while it is unlocked. The words after it go through the phone's own speech recognition.
- On some phones, such as Samsung, the screen stays on (dimmed) while a task runs, and goes to sleep again afterwards.
- Xiaomi, Oppo, Realme and OnePlus phones may need one more developer switch. Giko tells you which one.
- Setup needs Wi-Fi. Without Wi-Fi later on, web pages are read from pictures, which is slower.
- Some apps, such as banks, block screens like this one. Giko hands those over to you.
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
