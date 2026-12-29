# All on App - Release Checklist (target: 1 Jan 2027)

## 1. Generate your upload keystore (do this on YOUR computer, once)
Run in a terminal (Android Studio's Terminal tab works):

```
keytool -genkeypair -v -keystore autopilot-release.jks -alias autopilot -keyalg RSA -keysize 2048 -validity 10000
```

- Save the `.jks` file somewhere safe **outside** the project folder (or inside it, but never commit it - `.gitignore` already excludes it).
- You'll be asked for a store password, your name/org, and a key password. Write these down somewhere safe (a password manager). If you lose them, you can never update the app again under the same identity - you'd have to publish as a new app.

## 2. Wire the keystore into the build
1. Copy `keystore.properties.example` to `keystore.properties` (same folder as `settings.gradle.kts`).
2. Fill in the real path/passwords.
3. `keystore.properties` and `*.jks` are already git-ignored - don't remove that.

## 3. Build the signed release
Android Studio: **Build > Generate Signed App Bundle / APK** → choose **Android App Bundle (.aab)** (Play Store requires this format, not a raw APK) → select your keystore → build variant `release`.

Or from the command line: `./gradlew bundleRelease` (output in `app/build/outputs/bundle/release/`).

## 4. Before you submit
- [ ] Change `applicationId` in `app/build.gradle.kts` from `com.allonapp.planner` to your real reverse-domain package name (can't be changed after first publish)
- [ ] Bump `versionCode`/`versionName` for every future update
- [ ] Write a **privacy policy** (required by Play Store) - still needed even though there's no login/account. Disclose: the app queries Wikipedia (Fact Checker) and Open-Meteo (Reverse Alarm weather + city geocoding), both anonymous public APIs with no account or personal data attached; voice input is transcribed by the phone's own system voice recognizer, not sent to any server this app controls; all other data (tasks, habits, workouts, chat history) stays only on the device in a local database
- [ ] Fill in the Play Console's Data Safety form to match (network calls to Wikipedia/Open-Meteo; no data collected/shared beyond that)
- [ ] Test the release build (not just debug) on a real phone
- [ ] Prepare: app icon (done), 2-8 screenshots, a feature graphic (1024x500), short + full description
- [ ] Set a content rating via the Play Console questionnaire

## Status as of this build
- [x] All core modules built: Todo (+reminders), Habits (+reminders), Workout (+weekly stats), Voice, Fact Checker (Wikipedia + optional NVIDIA AI), Reverse Alarm
- [x] Drawer navigation, Settings screen, theme toggle, app icon, in-app logo
- [x] Runtime permission chain (notifications \u2192 exact alarms \u2192 battery optimization) requested automatically on first launch
- [x] Privacy Policy drafted (`PRIVACY_POLICY.md` - fill in date/email before publishing)
- [x] Play Store listing copy drafted (`PLAY_STORE_LISTING.md`)
- [x] Gradle signing config wired (needs your real keystore - see section 1-2 above)
- [ ] You still need to: test on-device, generate your keystore, change `applicationId`, build + test the actual signed release, take screenshots, submit

## No account, no API key, no backend cost
As of the current build, nothing in the app requires a user-provided API
key or an account - Fact Checker runs on free public Wikipedia/Open-Meteo
APIs and voice uses the phone's own built-in recognizer. That means this
app has no per-user running cost to you and nothing blocking a public
launch on that front. If you later want true AI chat/reasoning (not just
Wikipedia lookups), that would need either users bringing their own key
again or you standing up and paying for a backend - worth deciding
deliberately later, not something the current build needs.


## Before EVERY release (database safety)
1. Run `python3 tools/check_migrations.py`. It must print OK. If you changed an entity column (Todo, Habit, WorkoutEntry, ...), add a migration for it in AppDatabase.kt, raise `version`, and give the column `@ColumnInfo(defaultValue = ...)`: numbers as `"0"`, text as `"''"` (with the quotes), exactly like the SQL DEFAULT.
2. After the next successful build, commit the generated `app/schemas/` folder (Room writes one JSON per version). Never delete old ones.
3. The app no longer wipes the database when an upgrade path is missing (only for dev versions 1 to 7, which never shipped). A missing migration now crashes at start-up in testing instead of silently deleting user data: that is intentional.
4. Install the previous release, add some data, install the new build over it (do not uninstall), and check the data is still there.
