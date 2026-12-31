# Choose your AI

Giko has no AI of its own. You bring a key, and the phone talks straight to that provider.

| Provider | Cost |
|---|---|
| [Gemini](https://aistudio.google.com/apikey) (default) | Free to start, no card. Limits per minute and day, and Google may use what is sent to improve its products |
| [OpenRouter](https://openrouter.ai/keys) | One key for many AIs, such as Meta Muse Spark, Grok, DeepSeek and Qwen. Models ending in `:free` cost nothing, up to a daily limit |
| [OpenAI](https://platform.openai.com/api-keys) | Paid by use. Some ChatGPT plans include API credit |
| [Claude](https://platform.claude.com/settings/keys) | Paid by use. The Max, Ultra and Team plans include API credit |
| Your own server, such as Ollama | Free. Any address that speaks the OpenAI format works |

Costs were checked on the providers' own pages on 31 December 2026.

## Which model

- The model must be able to call tools. One that also reads pictures copes with more apps.
- Small, cheap models are quick but make more mistakes. Check the result when it matters.
- Giko was tested most with the small Gemini Flash-Lite model.

Tasks it did with that model on a Galaxy A06, timed one to four times each:

| Say | Done in |
|---|---|
| "How long is the drive from Kathmandu to Pokhara?" | 14 s |
| "I'm cooking carbonara tonight. Order what I need from FreshBasket" (a demo shop) | 13 to 26 s |
| "Maya just landed. Check the drive from Patan to Kathmandu airport and tell her in Chats how long I will take" (a demo chat) | 23 to 34 s |
| "Make the text on my phone one step bigger" | 25 s |
