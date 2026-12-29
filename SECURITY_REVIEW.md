# Security review (Nov 2026, v88)

Method: read the manifest and every component the new features added, grep for logging and raw SQL, run the logic tests. Rules followed: check secrets, error messages, exported components, untrusted input, backups. Not done: a penetration test, a dependency CVE scan (run `./gradlew dependencyCheckAnalyze` or use GitHub Dependabot), or a test on a real device.

## Fixed in v88
| # | Problem | Fix |
|---|---|---|
| 1 | The wallpaper file was included in Android cloud backup and device transfer, although the app says it "stays on this phone". | Excluded in `backup_rules.xml` and `data_extraction_rules.xml`. |
| 2 | Google account email/name and the wrapped backup passphrase were stored in `autopilot_prefs`, which Android backs up. After a restore the app would claim "signed in" with no session. | Moved to `autopilot_secrets` (already excluded from backups). Old values move over on first use. |
| 3 | The Spotify link was validated only when typed. A tampered backup file could store any link (for example `intent:` or `file:`), which the Workout music button would then open. | Checked again at the moment it is opened; anything not from open.spotify.com or `spotify:` falls back to the safe default. Tests added. |
| 4 | "Delete all my data" left the wallpaper file behind. | It now removes it. |
| 5 | Bonus streak freezes were not part of backups. | Added to the backup allowlist. |

## Checked and fine
- Every component except the launcher activity and the Health Connect rationale screen is `exported="false"`; no `FLAG_MUTABLE`; no cleartext HTTP; no WebView; no logging calls; no raw SQL outside migrations (Room uses parameters).
- Backup restore only accepts known setting names, is capped at 5 MB, and CSV export neutralises spreadsheet formulas.
- Google tokens are kept in memory only and sent only in an Authorization header. Weather and Drive errors never include the request URL (the weather URL contains the key).

## Accepted risks (know them)
- **The Google Weather API key is inside the app** and can be extracted. Protection = a daily quota cap and a budget alert (see GOOGLE_WEATHER_SETUP.md).
- **Other apps can open the main screen** with a `route` or `quick_add` extra (it is the launcher activity). Worst case: another screen or the quick-add dialog opens. No data is exposed.
- **Android Auto Backup** (a phone setting) can store the database and settings in the user's own Google account backup. Secrets are excluded. The privacy policy now says so.
- **Google Drive and file backups are plain JSON unless the user sets a backup passphrase.**
- Third-party libraries are not scanned here.

## Still to do before release (owner)
1. Turn on Dependabot or run a dependency scan.
2. Restrict and cap the Google keys (GOOGLE_SIGNIN_SETUP.md, GOOGLE_WEATHER_SETUP.md).
3. Test on a real phone: install, sign in, back up, restore on a second phone, then "Delete all my data".

## v96 (GitHub release)
Fixed: restore wiped data on a damaged file; signing files stayed on the build machine when the third-party release action ran.
Open: third-party GitHub Actions are pinned by tag, not commit SHA; no dependency CVE scan (enable Dependabot); alarms are not part of backups; not tested on a device.
