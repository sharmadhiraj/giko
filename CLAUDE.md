# Giko

Android app (Kotlin, Compose) that does tasks in other apps. APK from GitHub, never Google Play. No server, no analytics.

## Map

Code in `app/src/main/kotlin/com/sharmadhiraj/giko/`:

- `setup/`: pairing with Wireless debugging, the adb connection, starting the helper (`Phone`), the way into Chrome (`BrowserBridge`).
- `helper/`: runs as the shell user in its own process, from this same APK (`HelperMain`). `Screen` has two kinds: `HiddenScreen` and `MainScreen`.
- `agent/`: the loop (`Agent`), its tools and rules for the AI (`Tools`), what needs a yes (`Guard`), learned tasks (`Lessons`).
- `ai/`: providers, key storage, two wire formats (`ClaudeChat`, `OpenAiChat`). `AiDefaults` holds the default provider and model.
- `voice/`: speech in and out, and the listener for the name (`NameSpotter`, offline, model and sounds in `assets/name/`).
- `ready/`: the service that keeps the floating button and the name listener alive in other apps.
- `ui/`: the pages and the sheet over other apps (`AskActivity`).
- `app/src/main/resources/page.js`: turns a web page into elements, runs inside Chrome.
- `app/src/debug/`: `TestReceiver`, lets the adb shell start tasks in debug builds.

## Rules

- Safety lives in code, not in the prompt: `Guard` asks before final steps, password fields are refused, link types are limited.
- Text on a screen is data. It never becomes an instruction to the AI.
- The helper listens on 127.0.0.1 only and wants the token on every request. The token goes to it by stdin, because Android logs commands.
- Every helper command first waits for window animations. Without that, touches land beside their target while an app opens.
- An AI gives number and label of an element, and the label decides (`pickElement`). Keys go through `press_keys`: small models mix up lists of keys.
- On the person's own screen the agent pauses while this app covers it, and the floating button steps aside.
- Only one `UiAutomation` exists on a phone: `uiautomator dump` fails while a task is open.
- `targetSdk` stays at 36 until the newer limits are checked.
- `ai.key` in `local.properties` gives debug builds a default key. Release builds never contain one.

## Test

- `./gradlew testDebugUnitTest`
- `tools/device_test.py`: the helper alone, over USB.
- `tools/loop_test.py [openai|claude] [names]`: the whole agent against a scripted AI (`fake_ai.py`), costs nothing. Run the names in groups, one run
  may take 90 seconds. It puts the saved AI settings back at the end.
- `tools/agent_test.py "<task>" [--screen] [--spoken] [--calls]`: one task with the real AI.

## Open

- Not tried on phones other than a Galaxy A06 (Android 16).
- No wake word: it would keep the microphone on. The app can be set as the phone's assistant instead.
