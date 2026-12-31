# Giko: AI agent for Android

Say or type a task, and your phone does it in your real apps: it opens them, taps, types and reads, then tells you the result.
Free and open source. No root, no computer, no Shizuku, no accessibility service.

[<img src="screenshots/download.svg" width="236" alt="Download APK">](https://github.com/sharmadhiraj/giko/releases/latest/download/giko.apk)

Android 13 or newer. [How to install](docs/install.md) · [giko.sharmadhiraj.com](https://giko.sharmadhiraj.com/)

## Demo

Two everyday tasks. Giko orders what you need for breakfast, and asks before it buys. Then Maya wants to know when you will be home:
Giko looks up the drive in Google Maps and writes back. (A staged demo: the shop, the chat and the AI's answers are made up. The app and
the map are real. [How long real tasks take](docs/ai.md).)

<img src="screenshots/demo.gif" width="300" alt="A person types an order for a pancake breakfast. Giko fills the basket of a grocery app, asks, and orders. Then Maya asks when they will be home: Giko reads the drive in Google Maps and answers her in the chat">

## What it does

- **Works in your apps**, on a hidden screen while you use the phone, or in front of you.
- **Hands-free.** Say "Hey Giko", give the task, and hear the answer. Or type, and it stays silent.
- **Your own AI.** Gemini, OpenAI, Claude, OpenRouter, or a server at home. [Free options](docs/ai.md) exist.
- **Learns.** Steps that worked are remembered on the phone, so similar tasks get faster.

## Security

- Your task and the screens it works on go only to the AI you chose. No Giko server, account or analytics.
- Your key is encrypted on the phone.
- Sending, paying, booking and deleting need your yes. Passwords are always yours to type.
- The code is open, and GitHub builds and signs every APK from it.

[How it protects you, and its limits](docs/security.md)

## Giko, Skydive, Muse or Gemini?

OpenAI Skydive works on Mac and Windows, Meta Muse on a computer in the cloud, and Gemini in select apps on select phones. Giko works in the apps on
your own Android phone, with the AI you choose. [Full comparison](docs/compare.md)

## Docs

[Install](docs/install.md) · [Choose your AI](docs/ai.md) · [How it works](docs/how-it-works.md) · [Security](docs/security.md) ·
[Compare](docs/compare.md) · [Development](docs/development.md) · [Changelog](CHANGELOG.md)

## Credits

[libadb-android](https://github.com/MuntashirAkon/libadb-android), [spake2-java](https://github.com/MuntashirAkon/spake2-java) and
[Conscrypt](https://github.com/google/conscrypt) do the pairing, [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) listens for the name. Giko's own
code is under the [MIT licence](LICENSE).

---

Built by [Dhiraj Sharma](https://sharmadhiraj.com/), a software engineer building mobile apps, APIs and AI agents. Let's connect on
[LinkedIn](https://www.linkedin.com/in/dhiraj-sharma-84b7ba138/).
