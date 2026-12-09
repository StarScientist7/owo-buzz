# OWO Buzz

**A silent alarm for Android: it only vibrates, never rings.** For meetings, class and church.

Part of the **OWO** family, alongside [OWO Planner](https://github.com/StarScientist7/owo-planner), [OWO Volt](https://github.com/StarScientist7/owo-volt), [OWO TIK](https://github.com/StarScientist7/owo-tik), [OWO Sentinel](https://github.com/StarScientist7/owo-sentinel), [OWO DROP](https://github.com/StarScientist7/owo-drop), and the desktop [OWO Match Centre](https://github.com/StarScientist7/DLS-match-centre).

<p align="center">
  <img src="docs/screens/main.png" width="36%">
</p>

## What it does

- **Vibration only, always.** No sound, ever.
- **Watch-face look:** big thin times, and each buzz shows its vibration pattern as a little waveform.
- **Quick picks for meetings:** +15 min, +30 min, +1 h, +2 h.
- **When it buzzes:** the screen stays **dim** so it doesn't light up a dark room, soft rings ripple out in step with the vibration, and the big **Stop** / **Snooze 5 min** buttons are easy to hit without looking.
- Shows over the lock screen, survives reboots, follows the phone's light / dark mode.
- **Meet OWO:** a sleepy little character in the header, wearing a sleep mask. He dozes, practises buzzing with his pocket watch, counts sheep, stargazes at night and stretches with a cup of tea in the morning. He reacts when you set or remove a buzz and shares a sleepy fact if you're idle. Tap him to say hi, or pick him up and drop him. He never appears on the buzz screen
- **A short tour** on first open, plus occasional "did you know?" tips
- **Updates itself:** when a new version is out, it offers it in the app. On free Wi-Fi it downloads the update in the background, so installing is one tap.

## Install

1. Download **OWO-BUZZ** from **[Releases](../../releases)**. Android 8+.
2. Open it, allow notifications, and follow any banner it shows.

### TECNO / Infinix / itel phones (HiOS)
HiOS's **"Background power saving"** freezes downloaded apps when the screen goes off, so *any* downloaded alarm app (Alarmy too) only goes off when you wake the phone. OWO Buzz detects it and shows a banner: open **Settings**, search **"background power saving"** and switch it off. Its tiny **keep-alive** accessibility service reads nothing; it only helps HiOS leave the app awake.

## Build

```bash
./gradlew assembleDebug
```
Kotlin, no third-party libraries.

## Privacy

Your alarms stay on your phone. No account, no ads, no location tracking.

So the developer can see how many phones use OWO Buzz (right now, and ever), the app sends a few **anonymous** numbers to the OWO stats server (Google Firebase):

- a random ID made on first launch (not linked to your name, number, Google account or phone serial)
- once a day: the app version, your country (from the mobile network or SIM, not GPS), phone model, Android version, how many times you opened the app, and how many alarms you added that day
- while the app is on screen: a tiny "I'm here" ping every 3 seconds, so the live count stays accurate (about 2 MB per hour of screen time; nothing when the app is closed)

Only the developer can read these numbers.

## Support OWO ♥

OWO apps are free, with no ads, made by one person. If one of them made your day easier, a small tip helps keep them coming:

**MTN Mobile Money: 0780 449828**

(In the app: About → *Support OWO* copies the number and opens the MoMo menu for you.)

## Licence

Code: [GPL-3.0](LICENSE). Font: Outfit (SIL Open Font Licence 1.1, see `app/src/main/assets/fonts/OFL.txt`).
