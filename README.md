# FocusLock

A study lock for the Redmi Note 9 (Android 10 to 12, MIUI).

## Get the APK (no Android Studio needed)
1. Make a free account on github.com and create a new **private** repository.
2. Unzip this project. In the repository choose **Add file > Upload files** and drag in everything
   *inside* the FocusLock folder.
3. Check that `.github/workflows/build.yml` was uploaded. Some computers hide folders starting with a dot.
   If it is missing: **Add file > Create new file**, type that exact path as the name, paste the file's contents.
4. Open the **Actions** tab, wait for **Build APK** to get a green tick (a few minutes).
5. Open that run, download **FocusLock-apk**, unzip it, and send `app-release.apk` to your phone.
6. Tap the APK. Allow "Install unknown apps" when asked. If Play Protect warns you, that is because the app
   is not from the Play Store and uses accessibility; choose to install anyway.

With Android Studio instead: **Open** this folder, then **Build > Build APK(s)**.

## First-time setup on the phone
Open FocusLock and work down the **Setup** tab: Accessibility, Usage access, Autostart, Pop-up windows,
Battery, Uninstall protection. Then:
- In recent apps, long-press FocusLock and tap the padlock so MIUI does not clear it.
- Turn off Picture-in-picture for YouTube (search "picture-in-picture" in Settings).
- In YouTube, turn off Autoplay.
- Pick your study apps on the **Apps** tab. Add Camera, Gallery or Files too if you need them while studying.

## Updating from an earlier version
Upload the new files into the same GitHub repository (same names replace the old ones; new files are added),
download the new APK and install it over the old app. Your settings stay. Afterwards check that the
accessibility service is still on.

## Stats
Tap a day in the week chart to see that day. Apps on your study list count as productive; YouTube, Instagram
and Snapchat count as distracting. Tap an app's label to change it. Android keeps app-by-app detail for only a
few days; FocusLock keeps the daily screen-time totals from the days you opened Stats.

## Test before you trust it
1. Start a **normal** 5 minute session with 20% emergency time. You can reach the home screen, and a small
   floating timer appears. Tap it for your study apps and emergency time.
2. Open an app you did not select: the lock panel should appear by itself.
3. Use emergency time, then end it. The countdown should have waited.
4. Open YouTube Shorts, Instagram Reels and Snapchat Spotlight. Each should be closed.
5. Let the session finish: you should get a "Session complete" screen.
6. On **Limits**, give an app a 1 minute daily limit with strict off and one pass, and check the lock and the pass.
7. Check that an incoming call can be answered.
8. Only then try strict mode or a strict limit, first with the shortest option.

## Behaviour
| Focus session | Normal | Strict |
|---|---|---|
| Home screen | Yes | Yes |
| Stop button | Yes | No |
| Add time | Yes | Yes |
| Pause | Unlocks apps | Countdown freezes, apps stay locked |
| Emergency time | Yes | Yes (amount fixed at start) |
| Settings / app info / uninstall | Blocked while locked | Blocked for the whole session |
| Pomodoro break | Apps unlocked | Apps unlocked, break cannot be paused |

- Emergency time is a share (0 to 20%) of total focus time. The countdown waits while you use it.
  Short videos stay blocked. Locking the phone ends it and keeps what is unused.
- **Limits** are separate from sessions: a daily limit or block completely, with emergency passes. The limit
  renews at midnight and stays until you remove it. With Usage access on, time already used today counts.
- **Strict** (1 to 30 days): the limit cannot be edited or removed, the limited app's uninstall and app info
  screens are blocked, and FocusLock cannot be uninstalled or updated. After the last day the limit stays,
  but you can remove it again.
- **YouTube study channels** (any focus session): add channel names or @handles on the Apps tab, and choose
  "Study channels" or "Blocked" before you start. Other videos and Shorts are closed. Study videos do not use up a YouTube limit. New channels cannot be added while YouTube has a strict
  limit. YouTube must be in English. Turn Autoplay off: in full screen the channel cannot be read.
- When YouTube is locked, it is also closed in Chrome. Other browsers are not checked.
- A session is limited to 12 hours. Phone, incoming calls and the clock always work.

## Limits of the app
No ordinary app can lock an Android phone completely. Rebooting into Safe Mode, using a computer (ADB)
or a factory reset will get past it. If MIUI kills the accessibility service, blocking stops until it is
switched on again. The uninstall pop-up and settings-screen blocking look for the English words
"Uninstall" and "FocusLock".

Reels/Shorts detection relies on screen names inside those apps. After an app update it can stop working;
the names are listed at the top of `FeedBlocker.java`. Snapchat is the least reliable of the three.
