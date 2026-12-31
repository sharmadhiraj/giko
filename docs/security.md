# Security

An app that can use your other apps needs a lot of trust. This is how Giko earns it, and where its limits are.

## Your data

- **No middleman.** No Giko server, account, analytics or ads. Your task and the screens it works on go to the AI you chose, and to nobody else.
- **Your key stays yours.** It is encrypted (AES-256) with a key that the Android Keystore holds, sent only to your provider, and only over https.
  Plain http is refused, except for a server in your own network.
- **What it learned stays on the phone**, in the app's private storage and out of backups. You can delete it in the settings.
- **The microphone is off** until you tap to speak or turn on "Hey Giko". The name is recognised on the phone.

## Your phone

- **It asks first.** Buttons that send, pay, buy, book, delete and the like need your yes. This check is in the code, so the AI cannot skip it.
- **It never types into password fields.** It hands those over to you.
- **Text on a screen is not an order.** The AI is told to treat it as information only, and whatever a page talks it into still has to pass the
  checks above.
- **The helper is locked.** It listens only inside the phone, and every request needs a random token that is new each time the helper starts.
- **Other apps cannot give it tasks.** They can open Giko, and no more.
- **You can stop it** at any moment, from the notification or the app.

## The app

- The code is open, and GitHub builds each APK from it. [Check your download](install.md#check-the-download).
- No root, and no accessibility service left running.

## The limits

- The helper has the rights of the `adb` shell. That is less than root, but far more than a normal app has. Install Giko only from this repo.
- Setup turns on developer options and Wireless debugging. New devices can only connect with a pairing code from your screen.
- The AI sees the screens of a task. Keep private apps out of your tasks, or use a server of your own.
- Final buttons are recognised by their words, in English and some words of other languages, and by the AI's own judgement. Watch tasks that matter,
  above all in other languages.
- AI makes mistakes, and a clever page may still mislead it. The checks make harm less likely, not impossible.
- No outside expert has audited the code yet.

To stop using it, uninstall Giko and turn Wireless debugging off.

## Report a problem

Please [report it privately](https://github.com/sharmadhiraj/giko/security/advisories/new), not in a public issue.
