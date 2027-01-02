# Install Giko

You need a 64-bit phone with Android 13 or newer, and Wi-Fi for the setup. [Watch the setup](https://youtu.be/6ucDV3XlGcM) (37 seconds).

1. [Download giko.apk](https://github.com/sharmadhiraj/giko/releases/latest/download/giko.apk) on the phone and open it. If Android asks, allow your
   browser to install apps.
2. Open Giko and follow the one-time setup. It shows what is done and what comes next: Wi-Fi, developer options, Wireless debugging, and the pairing
   code. Read the 6 digits on the phone's page, then your notifications open and you type them into Giko's.
3. [Choose your AI](ai.md) and paste a key. The app shows where to get one.
4. Type a task, or tap and speak. For hands-free use, turn on "Answer to Hey Giko" in the settings.

## Update

Install the new APK over the old one: your settings stay. [Obtainium](https://github.com/ImranR98/Obtainium) can do it for you. Give it the address
of this repo.

## Check the download

Every release is signed with the same key, and Android refuses an update signed with another one.

Certificate SHA-256: `43:0D:DB:74:65:5A:84:93:87:B6:27:17:D3:75:BD:59:6D:6A:1C:98:3B:47:B7:5C:F7:BF:A3:27:06:47:29:15`

On a computer:

```sh
apksigner verify --print-certs giko.apk                # shows the certificate above
gh attestation verify giko.apk -R sharmadhiraj/giko    # proves GitHub built it from this code
```

`SHA256SUMS` is next to the APK on the [releases page](https://github.com/sharmadhiraj/giko/releases/latest).

## The setup does not work?

- No pop-up from Giko in the phone's settings: allow its notifications, and switch Do not disturb off.
- "That code did not work": swipe the notifications up, read the digits again, and type the 6 digits without the port number below them.
- The notification is gone: open Giko and tap "Open Wireless debugging" again.
- Still stuck: [tell us](https://github.com/sharmadhiraj/giko/issues) your phone and its Android version.

## Good to know

- Xiaomi, Oppo, Realme and OnePlus phones may need one more developer switch. Giko tells you which one.
- Without Wi-Fi later on, web pages are read from pictures, which is slower.
- On some phones, such as Samsung, the screen stays on (dimmed) while a task runs, and goes to sleep again afterwards.
- Some apps, such as banks, block screens like this one. Giko hands those over to you.
- To close Giko, drag its floating button to the cross at the bottom of the screen. Turn it on again in Giko's settings.
- In the phone's Settings app, Giko's floating button is hidden while it works. Android hides all floating buttons there.
- Giko is not on Google Play, which does not allow apps that work in other apps on their own.
- It was tested on a Samsung Galaxy A06 with Android 16. [Tell us](https://github.com/sharmadhiraj/giko/issues) how it does on yours.
