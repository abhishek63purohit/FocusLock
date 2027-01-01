# FocusLock

A free study lock for Android: focus sessions, daily app limits, Shorts and Reels blocking, and YouTube
study channels. No sign-up. Blocking works offline. The internet is used only for ads and the optional Groups
feature. Website: https://focuslock-app.pages.dev

Made by Abhishek Purohit, built with Claude.

## Install
FocusLock needs Accessibility to block apps. Because of that, Google Play Protect may stop an APK that arrives
through a chat app, browser or file manager. Two ways to install it:

- **With a computer:** turn on USB debugging on the phone and run `adb install app-release.apk`.
- **On the phone:** Play Store > profile > Play Protect > settings, turn off scanning, install, then
  **turn scanning on again**. Do this only for an APK you got from someone you trust. Under 18? Ask a parent.

If Accessibility is greyed out, tap it once, then open FocusLock's App info > menu > Allow restricted settings.

## Ads and Shop
FocusLock is free and shows ads from Google AdMob.

- **After a session:** when you are online and an ad is ready, one full-screen ad shows after you tap **Done**,
  at most 5 a day. There is no off switch. Your session is added to Stats and Groups when the ad closes.
- **Offline, or no ad:** Done saves your session at once. Ads never appear while a session is locked.
- **Shop** (in Settings): every avatar section starts locked. Only if you choose, watch 1 ad to unlock all hair
  styles, body styles, faces, accessories or skin tones, or 2 ads to unlock all backgrounds. What you already
  wear stays on. Ads closed early do not count. Unlocks are saved on this phone and are lost if you uninstall.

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
YouTube study mode. That, your settings, limits and screen time stay on the phone.

**Ads** need the internet. Google's ad software may collect your IP address, app and ad interactions,
diagnostics and device identifiers. FocusLock asks for non-personalised, G-rated ads. Full policy:
https://focuslock-app.pages.dev/privacy.html

**Groups is optional.** If you join, it signs in anonymously to Google Firebase and stores your nickname,
avatar number, groups and focus minutes (today and this week). Members of your group see them; public group
names are visible to all users. No real name, email, photo, app names or screen content is sent. **Delete my
Groups data** in the Groups tab removes your entries. Under 18? Ask your parent or guardian before joining.

"Send feedback" opens your email app, and you choose whether to send.

## Credits
Avatar drawings are from [Open Peeps](https://openpeeps.com) by Pablo Stanley, released into the public domain (CC0).

## Feedback
abhishek63purohit@gmail.com

## Building
GitHub Actions builds the APK. Add the repository secrets `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD`
(Settings > Secrets and variables > Actions), then run **Build APK**.
