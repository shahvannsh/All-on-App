# Launch All on App for $0 (no Play Store fee)

## What this path is
Publish a signed APK on GitHub Releases (free), a landing page on GitHub Pages (free), and let people install it directly ("sideloading"). Everything here costs nothing. It is a smaller launch than Google Play: no Play search, no automatic updates, and Android shows "unrecognised app" warnings.

## Facts to know (checked Oct 2026)
- **Android developer verification.** Google is adding identity checks for apps installed outside Play. Enforcement starts 30 Sep 2026 in Brazil, Indonesia, Singapore and Thailand, and goes global (India included) in 2027. A **free "limited distribution" account** exists for hobbyists: share with up to 20 devices, no ID, no fee. Distributing to more people later means a full-distribution registration, which has a $25 fee, the same one-time cost as a Play account. So $0 works for now, but plan for $25 in 2027 if you want unlimited installs.
- **Ads will not work in the free path.** AdMob serves live ads only for apps it can match to a store listing, so a GitHub APK would show nothing or only test ads. The app already handles this: ads (and the ad consent form) are switched on only when the app was installed from the Play Store, so sideload users see no empty banners. Free path = no ad revenue.
- **Samsung Galaxy Store is not free for individuals.** It requires "commercial seller" status with a D-U-N-S business number even for free apps. Skip it.
- Other free options: Aptoide, Uptodown and APKPure accept uploads (check each one's terms); **Obtainium** (free open-source app) installs and auto-updates apps straight from GitHub Releases. F-Droid needs fully open-source code, which All on App is not (AdMob, all rights reserved).

## One-time setup (about 45 minutes)
1. **GitHub**: create a free account and a **public** repository (public repos get free build minutes). Upload the project. `.gitignore` already keeps keys out.
2. **Rename the package** (before publishing anything): `python3 tools/rename_package.py com.allonapp.planner`
3. **Signing key** (back it up somewhere safe; if you lose it, users can never update):
   `keytool -genkeypair -v -keystore autopilot-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias autopilot`
   `base64 -w0 autopilot-release.jks > keystore.b64`
4. **Repository secrets** (Settings > Secrets and variables > Actions > Secrets): `KEYSTORE_BASE64` (contents of keystore.b64), `KEYSTORE_PASSWORD`, `KEY_ALIAS` (autopilot), `KEY_PASSWORD`, and optionally `OPENWEATHER_API_KEY`.
5. **Site and privacy page**: `python3 tools/make_site.py --repo YOUR_USER/YOUR_REPO --name "Your Name" --email you@example.com`, commit the `docs/` folder, then Settings > Pages > Deploy from branch > main > /docs. Add a repository **variable** `PRIVACY_POLICY_URL` = `https://YOUR_USER.github.io/YOUR_REPO/privacy.html` (Settings > Secrets and variables > Actions > Variables).
6. **Release**: `git tag v1.0 && git push origin v1.0`. The Release workflow builds and signs the APK and attaches it (with a SHA-256 checksum) to the Releases page. The Build workflow also compiles every push, so **compile errors show up in the Actions tab** without installing Android Studio.
7. Share `https://YOUR_USER.github.io/YOUR_REPO/`.

## Updating later
Bump `versionCode` and `versionName` in `app/build.gradle.kts`, tag `v1.1`, push. Users tap Settings > About > Check for updates (it opens the new release) or use Obtainium.

## When to move to Google Play
Pay the one-time $25 when you want Play discovery, auto-updates and ad revenue. Everything in `PLAY_CONSOLE_ANSWERS.md` then applies, and the same app turns ads on automatically for Play installs.
