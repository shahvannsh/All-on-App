# Google sign-in + Drive backup: one-time setup (owner steps)

The app code is ready. The feature stays hidden in the app until you add your Web client ID (step 5). Nothing here costs money.

How it works: the user signs in with Google (optional). The app uploads a backup to the user's OWN Google Drive, in a hidden app-only folder (scope `drive.appdata`). We run no server and never receive the data. On a new phone: sign in, tap "Restore that backup".

Google's docs list `drive.appdata` as a non-sensitive scope that needs only basic app verification, with no security assessment.

## Steps
1. Open console.cloud.google.com and create a project named "All on App".
2. APIs & Services > Library: enable "Google Drive API".
3. Google Auth Platform (OAuth consent screen):
   - App name: All on App. User support email and developer contact: yours.
   - Audience: External.
   - Data access: add the scope `.../auth/drive.appdata` (plus the default email, profile, openid).
   - Branding: app logo (brand/allonapp/kit/allonapp-app-icon-512.png), privacy policy link (your hosted privacy page).
   - Publishing status: move from "Testing" to "In production". While in Testing only listed test users can sign in and Google expires their tokens after 7 days. If Google asks for brand verification, follow its prompts; Google may want the privacy page on a domain you own, and a github.io address might not be accepted, in which case a cheap custom domain solves it.
4. Credentials > Create credentials > OAuth client ID > **Android** (create one per signing key):
   - Package name: `com.allonapp.planner` (use your final package name if you changed it).
   - SHA-1 of your debug key (easiest way, no typing): in Android Studio open the **Gradle** panel on the right edge, then expand **app > Tasks > android** and double-click **signingReport**. Read the result in the **Run** (or Build) panel at the bottom: find the "Variant: debug" block and copy the line starting with `SHA1:`.
     - Using the Terminal instead: open the **Terminal** tab at the bottom of Android Studio (the project folder is already selected) and type `gradlew signingReport` on Windows (`./gradlew signingReport` on Mac or Linux). The Terminal uses your computer's Java, so if it shows a Java version error, use the Gradle panel method above.
   - SHA-1 of your release/upload key (after you create it): in the same Terminal type `keytool -list -v -keystore path\to\your.jks` (keytool is inside Android Studio's `jbr\bin` folder if it is not found), enter the keystore password, and copy the `SHA1:` line. Play App Signing key: Play Console > App integrity > App signing key certificate SHA-1 (add this one after your first upload, otherwise sign-in fails for people who install from Google Play).
5. Credentials > Create credentials > OAuth client ID > **Web application** (needed by the Credential Manager API even though the app is Android). Copy its Client ID (ends in `.apps.googleusercontent.com`).
6. Put it in `local.properties` (not committed): `GOOGLE_WEB_CLIENT_ID=1234567890-abc.apps.googleusercontent.com`. Sync Gradle and rebuild.
7. Test on a real phone with Google Play services: Settings > Google account backup > Sign in with Google. Expect a Google account picker, then a Drive permission prompt, then "Backed up to Google Drive".
8. Test restore: install on a second phone (or uninstall/reinstall), sign in, choose "Restore that backup on this phone".

## Play Console / policy updates (do before release)
- Privacy policy: the new "Google sign-in and Drive backup (optional)" section is already added; re-host the page.
- Data safety form: declare optional collection of email address and name (sign-in/app functionality, not shared) and the backup file uploaded to the user's own Google Drive (app functionality, encrypted in transit, user can delete it: Drive settings > Manage apps > All on App > Delete hidden app data). Check Google's current Data safety help for exact wording.
- Listing: say sign-in is optional (already done in PLAY_STORE_LISTING.md).
- Follow Google's sign-in branding rules if you add a Google logo button (the app currently uses a plain text button).

## Known limits
- Backups are encrypted only if the user sets a backup passphrase (Settings > Backup passphrase). Without one the file in Drive is plain JSON.
- The newest 5 backups are kept. Restore always uses the newest one.
- Needs Google Play services (not available on some phones, e.g. certain Huawei devices). The folder backup still works there.
- If the user revokes access in their Google account, the daily backup silently stops until they open Settings and back up again.
