# Giko, Skydive, Muse and Gemini

Several AI agents can now use apps for you. They work in different places. Checked on 31 December 2026, on the makers' own pages.

| | Giko | [Gemini screen automation](https://support.google.com/gemini/answer/16940971) | [OpenAI Skydive](https://help.openai.com/en/articles/20001745-using-skydive) | [Meta Muse](https://about.fb.com/newsroom/introducing-muse-personal-ai-agent/) |
|---|---|---|---|---|
| Works in | The apps on your Android phone | Select apps on your Android phone | The apps on your computer | A cloud computer with its own browser, and services you connect |
| Runs on | Android 13 or newer, 64-bit | Pixel 10 and 11, Galaxy S26, Z Flip 8, Z Fold 8, Tab S12, Motorola Signature 27 | Mac (macOS 26 or newer) and Windows | iPhone, Android and web |
| Countries | Any | India, Japan, South Korea, UK, US | Pro plans: not in the EEA, UK and Switzerland | Started in the US |
| AI | The one you choose | Gemini | OpenAI | Muse Spark |
| Cost | Free, plus what your AI costs (free options exist) | Limited number of requests a day | ChatGPT Pro or Business Premium | Free for most uses, paid plans for more |
| Source code | Open (MIT) | Not published | Not published | Not published |

## Is there Skydive for Android?

Not from OpenAI: Skydive is part of the ChatGPT app for Mac and Windows. Some unofficial Android apps connect to it with a ChatGPT account. Giko does
not: it is a separate agent that does the same kind of work on a phone, with any AI that can call tools.

## Can I use Muse with Giko?

The Muse app, no. Its model, yes: Meta's Muse Spark models are on [OpenRouter](https://openrouter.ai/models?q=muse), which Giko supports.

## Open source phone agents

| | How it gets control | Works in the background | Licence |
|---|---|---|---|
| Giko | The phone's own Wireless debugging, nothing else to install | Yes | MIT |
| [OpenPhoneUse](https://github.com/joungminsung/OpenPhoneUse) | Accessibility service | No, on your screen | MIT |
| [Agent-VScreen](https://github.com/kilolonion/agent-vscreen) | Shizuku or root, for an AI agent you already run | Yes | MIT |
| [Zafiro](https://github.com/niki914/zafiro) | Shizuku or root for background work | Yes | MIT |
| [Operit](https://github.com/AAswordman/Operit) | Accessibility, Shizuku or root | Yes, with the right permissions | Its own |

Giko fits when you want hands-free tasks in your real apps, on a phone you already have, with your own AI. For work on a computer choose Skydive. For
errands on the web that go on while your phone is off, choose Muse.

Giko is an independent project. Skydive, ChatGPT, Muse, Gemini and the other names belong to their owners.
