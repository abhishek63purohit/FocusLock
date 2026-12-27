# FocusLock

A free study lock for Android: focus sessions, daily app limits, Shorts and Reels blocking, and YouTube
study channels. No ads, no account, and no internet permission, so your data stays on your phone.

Made by Abhishek Purohit, built with Claude.

## Install
FocusLock needs Accessibility to block apps. Because of that, Google Play Protect may stop an APK that arrives
through a chat app, browser or file manager. Two ways to install it:

- **With a computer:** turn on USB debugging on the phone and run `adb install app-release.apk`.
- **On the phone:** Play Store > profile > Play Protect > settings, turn off scanning, install, then
  **turn scanning on again**. Do this only for an APK you got from someone you trust. Under 18? Ask a parent.

If Accessibility is greyed out, tap it once, then open FocusLock's App info > menu > Allow restricted settings.

## First setup
Open the **Setup** tab and go from top to bottom. On Xiaomi phones also padlock FocusLock in recent apps.
Before trusting it, test one app limit, a short focus session and an incoming call. Try strict mode and
Uninstall protection with the shortest time first.

## Good to know
- Some screen checks expect the phone and YouTube to be in English.
- Some phones stop background apps. If blocking stops, turn Accessibility off and on.
- No ordinary app can lock a phone completely: Safe Mode, a computer or a factory reset get past it.
- A change inside YouTube, Instagram or Snapchat can break short-video or channel detection.

## Privacy
FocusLock uses Accessibility to see which app and short-video screen is open, and to read the channel name in
YouTube study mode. It stores your settings, limits and screen-time totals on the phone only. It sends nothing.
"Send feedback" opens your email app, and you choose whether to send.

## Feedback
abhishek63purohit@gmail.com

## Building
GitHub Actions builds the APK. Add the repository secrets `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD`
(Settings > Secrets and variables > Actions), then run **Build APK**.
