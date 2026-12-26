# FocusLock

A study lock for the Redmi Note 9 (Android 10 to 12, MIUI).

## Get the APK (no Android Studio needed)
1. Make a free account on github.com and create a new **private** repository.
2. Unzip this project. In the repository choose **Add file > Upload files** and drag in everything
   *inside* the FocusLock folder.
3. Check that `.github/workflows/build.yml` was uploaded. Some computers hide folders starting with a dot.
   If it is missing: **Add file > Create new file**, type that exact path as the name, paste the file's contents.
4. Open the **Actions** tab, wait for **Build APK** to get a green tick (a few minutes).
5. Open that run, download **FocusLock-apk**, unzip it, and send `app-debug.apk` to your phone.
6. Tap the APK. Allow "Install unknown apps" when asked. If Play Protect warns you, that is because the app
   is not from the Play Store and uses accessibility; choose to install anyway.

With Android Studio instead: **Open** this folder, then **Build > Build APK(s)**.

## First-time setup on the phone
Open FocusLock and work down the **Setup** tab: Accessibility, Usage access, Autostart, Pop-up windows,
Battery, Uninstall protection. Then:
- In recent apps, long-press FocusLock and tap the padlock so MIUI does not clear it.
- Turn off Picture-in-picture for YouTube (search "picture-in-picture" in Settings).
- Pick your study apps on the **Apps** tab. Add Camera, Gallery or Files too if you need them while studying.

## Test before you trust it
1. Start a **normal** 2 minute session. Press Home: you should see the lock screen.
2. Open an allowed app, then try an app you did not select.
3. Open YouTube Shorts, Instagram Reels and Snapchat Spotlight. Each should be closed.
4. Check that an incoming call can be answered.
5. Only then try a **2 minute strict** session: Settings and uninstall should be blocked.

## Behaviour
| | Normal | Strict |
|---|---|---|
| Stop button | Yes | No |
| Add time | Yes | Yes |
| Pause | Unlocks apps | Countdown freezes, apps stay locked |
| Settings / app info / uninstall | Blocked while locked | Blocked for the whole session, breaks included |
| Pomodoro break | Apps unlocked | Apps unlocked, break cannot be paused |

A session is limited to 12 hours. Phone, incoming calls and the clock always work.

## Limits
No ordinary app can lock an Android phone completely. Rebooting into Safe Mode, using a computer (ADB)
or a factory reset will get past it. The countdown ignores time while the phone is off, so a plain reboot
does not help. If MIUI kills the accessibility service, blocking stops until it is switched on again.

Reels/Shorts detection relies on screen names inside those apps. After an app update it can stop working;
the names are listed at the top of `FeedBlocker.java`. Snapchat is the least reliable of the three.
