# Privacy Policy for All on App

_Last updated: [fill in date before publishing]_

All on App ("the app") is developed by [your name / company]. This policy explains what data the app accesses and what happens to it.

## If you downloaded the app from GitHub
That version shows no ads and does not start the advertising SDK, so the parts of this policy about ads do not apply. Weather for the smart alarm comes from Open-Meteo, or from OpenWeather if you add your own key.

## Summary
All on App keeps your data on your device. It has no account system and no backend server of its own, and the developer does not collect, sell, or share your personal data. The app is free and shows ads through Google AdMob on two screens, so Google's advertising SDK handles some device data as described under "Ads" below. Your tasks, habits, workouts, health data and anything you type are never given to advertisers.

## Data stored on your device
Stored locally in the app's private storage and never sent to the developer:
- Tasks, reminder times, priorities and repeat settings
- Habits, schedules, daily check-ins, progress and streaks
- Workout entries, your workout plan and custom routines
- Your answers to the plan questionnaire (name, age, sex, height, weight, goal, experience, equipment, limitations, schedule and preferred times) and your body-weight log
- Daily water and protein totals
- Fact Checker conversation history
- Alarm settings and settings such as theme, privacy options and spoken-reply preference

Uninstalling the app deletes this data, unless you made a backup (see below).

## Backups you control
- **Manual backup:** you can export a backup file and restore it later. The file is saved where you choose.
- **Automatic backup:** if you turn it on, the app saves a backup file once a day into a folder you pick (for example a folder in your Google Drive). The files are not encrypted. They are stored with the storage provider you chose, under that provider's policies, not ours. You can turn this off at any time.
- Backup files never contain your Fact Checker API key.
- Android's own cloud backup may also back up the app's data to your Google account, under Google's policies. Your API key is excluded from that.

## Health Connect (optional)
If you choose "Connect health app" in Settings, the app asks Android's Health Connect for permission to **read** your steps, active calories burned, sleep and body weight. Health Connect is where apps such as Samsung Health, Google Fit, Fitbit and Garmin share your tracked data. The app reads it on your device to show today's totals, to fill in a step habit and to add your weight to your progress chart. This data is never uploaded, shared, sold, or used for advertising or ad targeting, and the app never writes to Health Connect. You can allow each type separately and revoke any of them at any time in Health Connect.

## Sharing your progress (optional)
"Share my week" creates a picture of your weekly totals (workout days, habit rate, study hours, best streak, level) on your device and hands it to the app you choose in Android's share sheet. Nothing is sent unless you pick an app and send it, and the picture is stored only in the app's temporary cache.

## Saathi (optional voice assistant)
Saathi mode lets you talk to the app. Speech recognition and speech output use Android's built-in services. By default Saathi runs on a built-in brain on your device and sends nothing anywhere (except a Wikipedia lookup if you ask a general question). If you add your own AI key in Settings (Anthropic, or the NVIDIA key used by Fact Checker), then each time you talk to Saathi, what you said and a short summary of your day (names of your open tasks and habits, whether they are done, today's workout name and first exercises, fitness goal and equipment, water and protein totals, your name if you entered it, upcoming exam subjects and topic progress, today's class subjects, names of flashcard decks due, and today's calendar events) are sent over HTTPS to that provider to produce a reply, under their privacy policy. Health Connect data (steps, calories, sleep, weight) and any location information are never included. Your key is stored encrypted on your device and you can remove it at any time in Settings. Saathi can add or complete tasks and habits and log workouts, water, protein and weight on your device when you ask.

## Ads
All on App is free and shows ads (Google AdMob) on the Today and Progress screens, never during workouts, sessions or alarms. To show ads, Google's advertising SDK may collect and use your device's advertising ID, IP address (approximate location), device and app information and ad interaction data, under Google's privacy policy. Where required by law (for example in the European Economic Area and the UK) the app first shows a consent form, and you can change your choice later in Settings > Ads > Ad privacy choices. On Android you can also reset or delete your advertising ID in the system privacy settings. Health, sleep, weight and activity data from Health Connect, and anything you type into the app, are never given to the ad SDK or used to choose ads.

## Features that contact an outside service
**Fact Checker (Wikipedia mode, default):** your question is sent to Wikipedia's public API to look up an article summary. No account, device ID, or personal identifier is attached.

**Fact Checker (NVIDIA AI mode, optional):** if you enter your own NVIDIA API key, your question and recent conversation history are sent to NVIDIA's API using your key, under NVIDIA's own privacy policy. Your key is stored encrypted on your device (Android Keystore) and is only sent to NVIDIA's API.

**Smart alarm (weather):** when you set a city for the smart alarm, your phone's built-in location lookup turns the city name into coordinates (this may contact Google's location service), and the app sends those coordinates, not your name or other details, to the Google Weather API to get the forecast. If you add your own OpenWeather key in Settings, or in development builds without a Google key, the OpenWeather or Open-Meteo services are used instead. Weather data is shown with its provider's credit. We do not store your weather requests.

**Voice commands and spoken replies:** when you tap the microphone, your phone's built-in speech recognition (controlled by your device maker or Google, not by this app) transcribes what you say. If you enable spoken replies, your phone's text-to-speech engine reads confirmations aloud. Voice commands are interpreted on your device.

**YouTube links:** the "Watch form" and "YouTube" buttons open a YouTube search in your browser or the YouTube app. That is then governed by YouTube's policies.

## Security
- Optional app lock uses your phone's fingerprint, face or screen lock. When on, the app hides its screen in recent apps and blocks screenshots.
- Optional lock-screen privacy hides task and habit names in notifications on the lock screen.
- Data in transit uses HTTPS only.

## Google sign-in and Drive backup (optional)
If you choose "Sign in with Google" in Settings, the app uses Google sign-in to learn the email address and name of your Google account. They are shown in Settings and kept on your device. The app also asks for permission to use a hidden app-data folder in your own Google Drive (the Google Drive "app data" permission). Your backup file (tasks, habits, workouts and settings; encrypted if you set a backup passphrase) is uploaded to that folder in your Google account. We run no servers, we never receive your backup, and the app cannot see your other Drive files. The newest five backups are kept. You can sign out at any time in Settings. Backups stay in your Drive until you delete them (Google Drive settings, Manage apps, delete hidden app data).

## Android backup
If Android's own backup is turned on in your phone settings, Android may store this app's data (tasks, habits, workouts and settings) in your own Google account backup. We do not receive it. API keys, Google account details, the backup passphrase and the background picture are excluded from that backup.

## Calendar (optional)
If you tap "Allow" on the Today screen, the app asks Android for permission to **read** the events in the calendars on your device. It shows today's events on the Today screen. The app never writes to or changes your calendar. Calendar events are read on your device and are not uploaded, except in one case: if you have added your own AI key for Saathi (see above), the titles and start times of today's events are included in the short summary sent to that AI provider so Saathi can plan around them. You can deny or revoke calendar access at any time in Android settings.

## Permissions the app requests, and why
- **Notifications:** task reminders, habit reminders, the daily briefing and alarms.
- **Exact alarms and full-screen notifications:** so reminders and alarms fire on time and the alarm screen can appear over the lock screen.
- **Microphone:** only when you tap the microphone button for voice commands.
- **Internet:** for ads, Fact Checker and the smart alarm's weather check.
- **Advertising ID (AD_ID):** used by the ads SDK; you can reset or delete it in Android settings.
- **Boot completed:** so alarms and reminders are re-armed after your phone restarts.
- **Vibrate:** for alarm and timer vibration.
- **Calendar: read events (optional):** to show today's events; described above.
- **Health Connect: read steps, active calories, sleep and weight (optional):** described above.

The app does not request access to contacts, photos, camera, call logs, SMS, or precise location.

## Children's privacy
All on App is not directed at children (it is for ages 18 and over) and does not knowingly collect personal data from anyone.

## Changes to this policy
If the app's data practices change, this policy will be updated and the date above will change.

## Contact
[your email address]
