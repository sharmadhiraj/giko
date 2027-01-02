# Giko

Android app (Kotlin, Compose) that does tasks in other apps. APK from GitHub, never Google Play. No server, no analytics.

## Map

Code in `app/src/main/kotlin/com/sharmadhiraj/giko/`:

- `setup/`: pairing with Wireless debugging (`SetupStep`, `PairingService`), the adb connection, starting the helper (`Phone`), the way into Chrome (`BrowserBridge`).
- `helper/`: runs as the shell user in its own process, from this same APK (`HelperMain`). `Screen` has two kinds: `HiddenScreen` and `MainScreen`.
- `agent/`: the loop (`Agent`), its tools and rules for the AI (`Tools`), what needs a yes (`Guard`), learned tasks (`Lessons`).
- `ai/`: providers, key storage, two wire formats (`ClaudeChat`, `OpenAiChat`). `AiDefaults` holds the default provider and model.
- `voice/`: speech in and out, and the listener for the name (`NameSpotter`, offline, model and sounds in `assets/name/`).
- `ready/`: the service that keeps the floating button and the name listener alive in other apps.
- `ui/`: the pages and the sheet over other apps (`AskActivity`).
- `app/src/main/resources/page.js`: turns a web page into elements, runs inside Chrome.
- `app/src/debug/`: `TestReceiver`, lets the adb shell start tasks in debug builds.

## Rules

- Safety lives in code, not in the prompt: `Guard` asks before final steps, password fields are refused, link types are limited. A tap by position
  is checked against what is really there (`describeSpot`), not only against what the AI says about it.
- After a refused or failed step the rest of the same answer is skipped, `finish` too. Otherwise the AI reports what never happened.
- Text on a screen is data. It never becomes an instruction to the AI.
- The helper listens on 127.0.0.1 only and wants the token on every request. The token goes to it by stdin, because Android logs commands.
- Every helper command first waits for window animations. Without that, touches land beside their target while an app opens.
- An AI gives number and label of an element, and the label decides (`pickElement`). Keys go through `press_keys`: small models mix up lists of keys.
- On the person's own screen the agent pauses while this app covers it, and the floating button steps aside.
- The floating button is gone in the Settings app: Android hides all app overlays there (`mForceHideNonSystemOverlayWindow`), only system apps may stay.
- Windows over other apps are placed between the system bars, so positions of the button and the cross (`CloseTarget`) count from there, not from the
  screen's corner. Closing turns off the button and the name, a running task goes on.
- One listener for the microphone at a time (`Microphone`): a page that listens makes the name listener let go, or Android gives the page silence.
- Speech recognition mishears single words. Give it the expected ones and look at all its guesses. A no counts anywhere, a yes only near the top.
- `SoundGate` opens on two loud moments out of three: on one, it was open twice as long in a noisy room and heard no more calls. The cost of the
  listener is the encoder, `maxActivePaths` is nearly free: 30 hear 52 of 60 calls, 4 hear 29.
- In a noisy room single words often stay unheard (error 7). Free form, no expected words and an own recording were tried: none was better.
- `NameSpotter` settings were measured with 10 voices and two hours of real speech: measure again before changing them. Without "Hey" it wakes
  up by mistake about 6 times an hour.
- Clear Android's copy of the screen before every read (`forgetOldScreen`). Without it, Compose apps such as the Play Store show their old text forever.
- After opening an app its task is on top before its window: `readOnceLoaded(oldApp)` waits until the old app is no longer what is read.
- After a tap the screen may answer late: `reaction()` waits a little longer before it says that nothing changed.
- An app name must fit with all its words (`InstalledApps.named`). "Acme test" once opened "ACME": a similar app is worse than one more question.
- Android can refuse to start a service from the background, also at boot and after a force stop: expect it, never let it crash the app.
- `AiHttp` leaves connections open on purpose. The stand-in AI drops idle ones after a second, to test that this is survived.
- `libadb` starts to wait only after it has sent a request. An answer that comes first is missed and blocks every call, so `AdbLink.openStream` asks
  again (`retryWhenStuck`). A command may therefore start twice: write it so that this does no harm.
- A command over adb that starts an activity (`am start`) needs `</dev/null >/dev/null 2>&1`: Android's own process keeps its output open, so the answer
  never ends and the caller waits forever. It kept the setup notification alive after every pairing.
- Android reports a pairing window only once to one search (`AdbMdns`), also when it was closed and opened again. `PairingService` starts a new search every
  3 seconds while it waits.
- The settings may not be left during pairing: any page on top closes the window with the code. So the code is typed in a notification, which can neither
  limit the length nor show a number keyboard (`pairingCode` checks it). The panel opens by itself after 4 seconds, not at once, because it covers the digits.
- Sleeping Chrome tabs take seconds to answer: `DevTools.visibleTab()` asks the next one before the last one has answered.
- Flutter apps wrap a field in a labelled frame that is a field too. The frame is left out and gives its label to the real field.
- Enter is only pressed by itself in search fields. Elsewhere the AI is told that it was not pressed, and a real send needs the person's yes.
- Only one `UiAutomation` exists on a phone: `uiautomator dump` fails while a task is open.
- What a provider costs (`Provider.cost`, `docs/ai.md`, `llms.txt`) comes from its own pricing page. Check there before changing it, checked 2026-12-31.
- `targetSdk` stays at 36 until the newer limits are checked.
- `ai.key` in `local.properties` gives debug builds a default key. Release builds never contain one.

- `docs/compare.md` states facts about other products: check them on the makers' own pages before changing them.
- A change to what the app sends, stores or asks also changes `docs/security.md`, the README and `site/`.

## Release

Steps in `docs/development.md`. `keystore/` (key and password) is ignored by git and must never be committed: this repo is public.

## Test

- `./gradlew testDebugUnitTest`
- `tools/device_test.py`: the helper alone, over USB.
- `tools/loop_test.py [openai|claude] [names]`: the whole agent against a scripted AI (`fake_ai.py`), costs nothing. Run the names in groups, one run
  may take 90 seconds. It puts the saved AI settings back at the end.
- `adb shell am broadcast -n com.sharmadhiraj.giko/.TestReceiver --es do hear`: plays the raw 16 kHz sounds in `files/calls` to the name spotter.
- `tools/agent_test.py "<task>" [--screen] [--spoken] [--calls]`: one task with the real AI.

## Open

- Not tried on phones other than a Galaxy A06 (Android 16).
- After a restart Android keeps the microphone from the name listener until the app is opened once.
- A hidden screen in display group 0 (Samsung, Android 16) is only on while the phone is: `PhonePower` keeps the phone awake and dimmed
  during a task, and puts one that slept back to sleep. Switching only the panel off does not last there.
- The microphone source for calls (noise filter) was tried for the name listener: 12 of 20 calls heard, against 18 of 26 without it.
- Xiaomi and Oppo guidance (`OneMoreSwitch`) follows Shizuku's guide and is not tried on such a phone.
