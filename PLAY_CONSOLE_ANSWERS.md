# Play Console answers for All on App (draft - verify each against the live form)

App: All on App, package `com.allonapp.planner` (change `yourname` before the first upload - it can never be changed after), versionCode 1, minSdk 26, targetSdk 36.
Facts below come from the v25 source. If you change behaviour, change the answers.

## 1. App content
| Question | Answer |
|---|---|
| Ads | **Yes** (Google AdMob banners on Today and Progress) |
| Target age | 18 and over (decided). Not in the Designed for Families program |
| Contains user accounts | No - no sign-in, no server of ours |
| Government / news / financial app | No |
| Health features | Yes: fitness plan and tracking (not a medical device); optional Health Connect step count |
| Content rating (IARC) | Category: Utility/Productivity or Reference. Violence, sex, language, drugs, gambling, user-to-user sharing, location sharing: all No. Expect an "Everyone" rating |
| App category | Health & Fitness (alternative: Productivity) |

## 2. Data safety form
**Collected by you (the developer): nothing**; there is no server and no analytics of your own. But the **AdMob SDK collects data** and Play counts that as collected and shared, so declare the rows marked "Ads SDK" below. Everything else stays on the device.
Off-device transmissions the form must still account for (all HTTPS, only when you use the feature):
| Feature | Goes to | What | Declare |
|---|---|---|---|
| Fact Checker (Wikipedia mode) | wikipedia.org | the question you type or say | Shared: "Other user-generated content", purpose App functionality, not collected by you, optional |
| Fact Checker (NVIDIA mode, own key) | integrate.api.nvidia.com | question + recent chat | same row as above; user supplies their own key |
| Weather-aware alarm | weather.googleapis.com (Google Weather API); the phone's own geocoder turns the city into coordinates | coordinates of the city you set (no name, no other data) | Shared: "Approximate location", purpose App functionality, optional |
| Saathi with a user-supplied AI key | api.anthropic.com or integrate.api.nvidia.com | what the user says + a short summary of tasks, habits, workout name, water/protein totals, and today's calendar event titles/times if calendar access was granted | Shared: "Other user-generated content" and "App activity", purpose App functionality, optional (off unless the user adds their own key). Never Health Connect data |
| Ads SDK (AdMob) | Google | Device or other IDs (advertising ID), Approximate location (IP), App interactions, Diagnostics, device/app info | Collected and shared, purpose Advertising or marketing (plus Analytics/Fraud prevention as the AdMob data-disclosure page lists). Not optional where consent is not required; EEA/UK users get the consent form. Follow Google's current "AdMob data disclosure" page exactly |
| Voice commands | Android's speech recognizer (Google on most phones) | microphone audio | Audio is processed by the system service, not sent by the app itself. Declare "Voice or sound recordings" as processed ephemerally if the form asks about speech services |
| Health Connect (steps, active calories, sleep, weight; read only) | stays on device | health and fitness data | Not collected or shared. **Never pass it to the ads SDK**: Play prohibits using Health Connect data for ads. Declared in the Health Connect form below |
Other answers: data encrypted in transit: Yes. Users can request data deletion: not applicable for server data (no account, nothing stored by you); local data is erased by uninstalling or by Settings > About > Delete all my data. First-run consent and 18+ screen exist in the app. Independent security review: No. Play Families: no.
When unsure whether a transfer counts as "sharing", declare it. Over-disclosing is safe; under-disclosing causes rejections.

## 3. Permission declarations
| Permission | Why (use these words) | Risk |
|---|---|---|
| RECORD_AUDIO | Voice commands to add tasks, habits and workouts. Only while the user taps the mic | low |
| POST_NOTIFICATIONS | Task, habit and alarm reminders, daily briefing | low |
| USE_EXACT_ALARM | Alarm clock feature: a user-set wake-up alarm that must ring at the exact time | **medium**: Play only allows it when alarms are a core feature. All on App's alarm is a headline feature, but if a reviewer disagrees, drop USE_EXACT_ALARM and keep only SCHEDULE_EXACT_ALARM (the app already asks for it and the Reliability screen guides the user) |
| SCHEDULE_EXACT_ALARM | Same, user-granted fallback | low |
| USE_FULL_SCREEN_INTENT | Show the alarm screen over the lock screen when an alarm rings. Declare in Console (Android 14+) as "alarm" use | medium |
| RECEIVE_BOOT_COMPLETED | Re-arm alarms and reminders after a restart | low |
| VIBRATE | Rest-timer buzz | low |
| INTERNET | Weather, Fact Checker | low |
| READ_CALENDAR | Optional, user-prompted: shows today's calendar events on the Today screen. Read-only, processed on device | low (sensitive group: describe in Data safety) |
| health.READ_STEPS, READ_ACTIVE_CALORIES_BURNED, READ_SLEEP, READ_WEIGHT | Optional read-only dashboard of data the user tracks in Samsung Health, Google Fit, Fitbit or Garmin | needs the Health Connect form (four data types) |
| com.google.android.gms.permission.AD_ID | Advertising ID for AdMob. In the Console "Advertising ID" declaration answer Yes, purpose Advertising | low |
Removed already: REQUEST_IGNORE_BATTERY_OPTIMIZATIONS (Play-restricted).

## 4. Health Connect declaration (paste-ready)
- Data types: Steps, Active calories burned, Sleep, Weight, all read only. Not written, not stored on a server, not shared, never used for advertising.
- Use: "Shows today's steps, active calories and sleep on the home screen, fills an optional walking habit, and adds the user's weight to their progress chart. The user turns each type on in Settings and can revoke it any time."
- Ads on the same screen: say honestly that banner ads appear on Today and Progress; state that Health Connect data is never sent to the ad SDK or used to select ads.
- Privacy policy: the "Health Connect (optional)" section of `PRIVACY_POLICY.md`, hosted at a public URL.
- If you want to skip this form for the first release, delete the Health Connect pieces (see `TEST_PLAN.md` section 17) and add them in an update.

## 5. Store listing
- Title: All on App (check it is free; consider "All on App: Plan, Habits, Workouts" if taken). Short and full descriptions: `PLAY_STORE_LISTING.md`. Hindi and Marathi short descriptions are drafts.
- Graphics: `icon_512.png`, `feature_graphic_1024x500.png`, 2-8 phone screenshots (send me yours and I frame them).
- Contact email, privacy policy URL (must be public, not a file in the zip), developer name and country.
- Disclaimers: the health note is in the full description. Do not claim to diagnose, treat or cure anything.

## 6. Pricing (decided: free with ads)
- Price: Free. App contains ads: Yes.
- AdMob: create an AdMob account, add the app, create one Banner ad unit, then put `ADMOB_APP_ID` and `ADMOB_BANNER_ID` in `local.properties` (see `local.properties.example`). Until then the app uses Google's test ads. Never click your own live ads.
- Link the AdMob app to the Play listing after the first release; complete AdMob's payments profile.
- Placement rules already followed: no ads in workouts, sessions, alarms, notifications or on Settings; banners are separated from buttons to avoid accidental taps.
- Later option (does not break the free promise): an optional one-time "remove ads" purchase.

## 7. Launch checklist
- [ ] AdMob account, real ad unit ids in local.properties, release build shows no "TEST" label
- [ ] Google Weather key in local.properties (GOOGLE_WEATHER_KEY), restricted to the Weather API and to this app: see GOOGLE_WEATHER_SETUP.md
- [ ] Install the closed-test build from Play (not as a loose APK): ads only turn on for Play installs
- [x] Package name set to com.allonapp.planner (done with tools/rename_package.py; if Android Studio complains, Sync + Clean Project)
- [ ] Release keystore created and backed up (`keystore.properties.example`); never lose it
- [ ] `./gradlew bundleRelease` gives a signed .aab; test the release build on the S25 (minified)
- [ ] versionCode 1, versionName 1.0
- [x] Privacy policy page built: `privacy_policy.html` (Vannsh Shah, shahvannsh@gmail.com). Still to do: host it at a public URL and paste the URL in Play Console, and set PRIVACY_POLICY_URL in local.properties
- [ ] Developer account verified; closed test with 12+ testers for 14 days, then apply for production
- [ ] Data safety, content rating, target audience, Health Connect and full-screen-intent forms done
- [ ] TEST_PLAN sections 1-18 passed on a real device
- [ ] Copyright filing started (`COPYRIGHT_FILING.md`)


## Google sign-in + Drive backup (added Nov 2026)
| Item | Answer |
|---|---|
| Account creation | Optional "Sign in with Google" for backup only. The app works fully without it. |
| Personal info | Email address and name: collected only if the user signs in, kept on the device, used for app functionality (backup), not shared, optional. |
| User content | Backup file uploaded to the user's own Google Drive hidden app folder (scope drive.appdata): app functionality, encrypted in transit, optional, user can delete it in Drive settings. We operate no server. |
| OAuth scope | https://www.googleapis.com/auth/drive.appdata (non-sensitive) |
| Account deletion URL | Not required while no account is created on our side; explain in the policy how to delete hidden app data in Drive. Check the current Play requirement before release. |
Check Google's Data safety help for exact wording before you submit.
