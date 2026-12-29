# All on App - Launch Guide (step by step)

Written 4 Nov 2026. Target: live on Google Play before 1 Jan 2027. Dates are estimates; Google's rules and fees change, so confirm on the official pages. Not legal advice.

Other files in this folder already cover the details: RELEASE_CHECKLIST.md (keystore + signed build), PRIVACY_POLICY.md / privacy_policy.html, PLAY_STORE_LISTING.md, PLAY_CONSOLE_ANSWERS.md, COPYRIGHT_FILING.md, DISTRIBUTION_FREE.md (free non-Play route).

## Timeline at a glance
| When | Goal |
|---|---|
| By 8 Nov | Latest build compiles and runs on your phone. App name chosen. |
| By 12 Nov | Trademark/name search done. Play developer account created (identity checks can take days). |
| By 18 Nov | Keystore made and backed up. Privacy policy hosted. Licenses screen + weather decision done. |
| By 22 Nov | Signed release tested on a phone. Uploaded to a CLOSED test. 12+ testers invited and opted in. |
| 22 Nov - 6 Dec | Closed test runs 14 days in a row. Fill all Play Console forms meanwhile. |
| ~7 Dec | Apply for production access. Review takes a few days to about a week. |
| Mid-Dec | Live. Keep 2 weeks of buffer before 1 Jan. |
The 14-day clock only counts days when 12+ testers stay opted in, so recruit early.

## Phase 1 - Make the app ready
- [ ] 1. Build the newest zip (v66 or later) in Android Studio. Fix any error, or send it to Claude.
- [ ] 2. Run unit tests: `./gradlew testDebugUnitTest`.
- [ ] 3. Install on a real phone and walk through TEST_PLAN.md. Test the RELEASE build too, not only debug.
- [x] 4. (DONE: "All on App", confirmed by owner 5 Nov 2026) Choose the final app name. NOTE (Nov 2026): "Synapse AI" has serious conflicts (existing "Synapse - AI Notes & Tasks" app, registered SYNAPSEAI trademark, others) - clear it properly or pick another name (see HANDOFF.md). "All on App" is a crowded name and Tesla uses it for driver assist. Search the name on the Play Store, IP India trademark search (ipindia.gov.in), and USPTO/EUIPO. Prefer something distinctive, e.g. "All on App Day Planner" or a new word.
- [x] 5. (DONE: com.allonapp.planner; change it again only BEFORE first upload if it is taken) Rename the package to match: `python3 tools/rename_package.py com.yourname.appname`. Do this BEFORE the first upload; it cannot change later.
- [ ] 6. Bump `versionCode` / `versionName` in app/build.gradle.kts for every upload (each upload needs a higher versionCode).

## Phase 2 - Copyright and licensing fixes
- [x] 7. (DECIDED 11 Nov: keep ads, use the Google Weather API: follow GOOGLE_WEATHER_SETUP.md; Open-Meteo stays only as a development fallback) Old note: Weather (Open-Meteo): the free API is for NON-commercial use only, and the app has ads. Choose one: (a) email info@open-meteo.com about a commercial plan, (b) switch to another weather source with commercial terms, (c) remove weather, (d) remove ads. The credit "Weather data by Open-Meteo.com" with a link is now in the app (Alarm screen + About screen) - DONE in v68; the commercial-use decision is still yours.
- [x] 8. (DONE v68) Wikipedia (Fact Checker): show the source page name and a link on each answer (text is CC BY-SA, which needs credit).
- [x] 9. (DONE v68, Settings > About and licenses) Add an "About and licenses" screen: Poppins font (SIL OFL 1.1, include license text), Jetpack Compose / Room / WorkManager and other libraries (Apache 2.0), Open-Meteo, Wikipedia, Material icons.
- [ ] 10. Fix the copyright notice: copyright/NOTICE.txt must carry your correct legal name.
- [ ] 11. Register copyright (optional, about Rs 500): follow COPYRIGHT_FILING.md at copyright.gov.in. Can be done in parallel at any time. The source-code PDF is copyright/Autopilot_source_code_deposit.pdf (regenerate: `python3 copyright/make_deposit_pdf.py`).
- [ ] 12. Optional later: trademark filing for the name/logo (Class 9 and 42) on ipindia.gov.in.

## Phase 3 - Accounts and signing
- [ ] 13. Create the Google Play developer account at play.google.com/console ($25 one time). Use a real name and details; Google verifies identity. A personal account created after 13 Nov 2023 needs the closed test below.
- [ ] 13b. Google sign-in backup: follow GOOGLE_SIGNIN_SETUP.md (Google Cloud project, OAuth clients, SHA-1 keys, Web client ID in local.properties). Add the Play App Signing SHA-1 after your first upload.
- [ ] 14. Make your signing key (RELEASE_CHECKLIST.md section 1). Back it up in 2 places (USB + password manager). If you lose it you cannot update the app. NEVER share keystore.properties or the .jks file with anyone, including Claude.
- [ ] 15. Host the privacy policy at a public https link (GitHub Pages is free; tools/make_privacy_page.py builds the page). Put your contact email and date in it.

## Phase 4 - Play Console setup (app content section)
- [ ] 16. Create the app: name, default language, "App", "Free", accept declarations.
- [ ] 17. Privacy policy URL from step 15.
- [ ] 18. Ads: declare "contains ads" (AdMob). Replace AdMob test IDs with your real IDs in your private config before the release build (the build blocks release with test IDs).
- [ ] 19. Data safety form: use PLAY_CONSOLE_ANSWERS.md. Mention: calendar read on device, Health Connect data read on device, network calls (Wikipedia, weather), optional AI key (Saathi) sends a short summary incl. today's calendar titles to the provider the user chose, ads/advertising ID from AdMob.
- [ ] 20. Content rating questionnaire (IARC). Target audience: not primarily for children.
- [ ] 21. Permission declarations to check in the Console: Health Connect (health data declaration), exact alarms (alarm/reminder use), calendar read (explain: shows today's events). Confirm the exact forms Google shows you.
- [ ] 22. Store listing: title, short and full description (PLAY_STORE_LISTING.md), icon 512 (store_assets/icon_512.png), feature graphic 1024x500 (store_assets/feature_graphic_1024x500.png), 2-8 real phone screenshots (take them on your phone after the glass UI is final).

## Phase 5 - Closed test, then production
- [ ] 23. Build the signed bundle: `./gradlew bundleRelease` (output in app/build/outputs/bundle/release/). Upload the .aab to Testing > Closed testing.
- [ ] 24. Invite 12+ testers (friends, classmates, family) by email or a Google Group. They must accept the invite link and STAY opted in for 14 days in a row. Ask them to open the app a few times and send feedback.
- [ ] 25. After 14 days, in Play Console apply for production access (a short questionnaire about your testing).
- [ ] 26. Fix any problems testers report, upload a new build to the same closed test if needed (higher versionCode).
- [ ] 27. When approved: create the production release, choose countries (India first is fine), submit for review.
- [ ] 28. After launch: reply to reviews, watch crash reports in Play Console, keep the keystore safe, bump versionCode for every update.

## If you hit the deadline problem
If the account or closed test slips, the free route in DISTRIBUTION_FREE.md (GitHub Releases APK) works without waiting, but ads will not show and users see "unrecognised app" warnings.
