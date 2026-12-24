# Releasing Watchd

## One-time setup

For now, releases go to GitHub Releases as a signed APK. The Play Store comes later, and its steps are at the end.

1. **Upload key.** Create a keystore and keep it out of the repo:

   ```sh
   keytool -genkeypair -v -keystore watchd-upload.jks -alias watchd -keyalg RSA -keysize 4096 -validity 10000
   ```

   Back it up. Every APK you publish must be signed with the same key, or people can't install updates over it. With Play App Signing it becomes only the upload key.

2. **GitHub secrets.** Add these to the `play-store` environment (Settings → Environments), or as repository secrets:

   | Secret | Needed | Value |
   | --- | --- | --- |
   | `WATCHD_KEYSTORE_BASE64` | Yes | `base64 -w0 watchd-upload.jks` |
   | `WATCHD_KEYSTORE_PASSWORD`, `WATCHD_KEY_ALIAS`, `WATCHD_KEY_PASSWORD` | Yes | From step 1 |
   | `TMDB_READ_TOKEN` | For movies and TV | themoviedb.org → Settings → API → "API Read Access Token" |
   | `TRAKT_CLIENT_ID` | For Trakt sign-in | app.trakt.tv/apps, redirect URIs `https://watchd.thecodingant.in/auth/trakt` (and `watchd://auth/trakt` on the Development app). Use the **Production** app's client ID for public releases: a Development app lets in only you and up to 16 invited people. See "Trakt production access" below. |
   | `ANILIST_CLIENT_ID` | For AniList sign-in and list sync | anilist.co/settings/developer → Create client, redirect URL `watchd://auth/anilist`. Only the numeric ID; no secret. |
   | `TRAKT_CLIENT_SECRET` | No | Only for Trakt apps that were issued one. Sign-in uses PKCE. |
   | `PLAY_SERVICE_ACCOUNT_JSON` | No | Turns on the Play upload (see below) |

3. **Website.** In repo settings → Pages, set the source to "GitHub Actions". The `Website` workflow deploys `website/` from the default branch. The site is served at `watchd.thecodingant.in`: add a DNS `CNAME` record `watchd` → `nitesh000.github.io` at the `thecodingant.in` DNS host, then enter `watchd.thecodingant.in` under **Custom domain** in the same Pages settings and tick **Enforce HTTPS** once the certificate is issued. (`website/CNAME` records the domain, but with Actions deploys GitHub reads it from the setting, not the file.)

4. **Trakt production access.** A new Trakt app is a *Development* app: only you and up to 16 people you invite (its sign-in list) can sign in. For everyone else, open the app at app.trakt.tv/apps and choose **Request Production access**:
   - Description, a link (the website or this repo), privacy policy `https://watchd.thecodingant.in/privacy.html`, and a page with "Watchd uses Trakt but is not endorsed or certified by Trakt" (the README and the website credits).
   - Ask for **sign-in (PKCE)**, not read-only: a read-only Production app answers every sign-in with "not allowed", the owner's too.
   - Redirect URI `https://watchd.thecodingant.in/auth/trakt`. Production apps refuse custom schemes such as `watchd://`; the app opens this address as a verified App Link (`website/.well-known/assetlinks.json`).
   - Put the Production app's client ID in the `TRAKT_CLIENT_ID` secret, set the `TRAKT_REDIRECT_URI` secret to `https://watchd.thecodingant.in/auth/trakt` (the default is `watchd://auth/trakt`, which only Development apps accept), and run a release. The website must be live on the domain first, so Android can verify the App Link. Keep the Development app (with both redirect URIs) for debug builds.
   - On Google Play with Play App Signing, add the Play signing certificate's SHA-256 (Play Console → App integrity) to `assetlinks.json` too, or the App Link won't verify for Play installs (the fallback page still works).

## Every release

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add a section to `CHANGELOG.md` and write `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` (500 characters or fewer). It becomes the GitHub Release notes.
3. Run the full check and a release build:

   ```sh
   ./gradlew ktlintCheck detekt testDebugUnitTest assembleDebug lintDebug
   ./gradlew assembleRelease   # R8 on; signs with the debug key if no keystore is set
   ```

4. Install the release APK on a device and smoke-test it: sign in, mark an episode watched, open an anime page, run Sync now, add a widget and share an image.
5. Run the **Release** workflow on `main` (Actions → Release → Run workflow), or push a tag `v<versionName>`. It builds the signed APK and bundle, creates the tag if needed, and publishes a GitHub Release with the APK. Its **Release type** input picks the GitHub release type: `auto` (the default) marks versions starting with `0.` as pre-releases, `full` publishes a regular release marked as the latest, and `prerelease` always marks a pre-release. A tag push always uses `auto`.

## Later: Google Play

1. **Play Console.** Create the app with package `in.thecodingant.watchd`. Fill in:
   - The store listing, from `fastlane/metadata/android/en-US/` (see `fastlane/README.md`).
   - Privacy policy URL: https://watchd.thecodingant.in/privacy.html
   - Data safety: no data collected or shared by the developer. Trakt, TMDB and AniList requests go straight from the device to those services. Trakt tokens are stored on the device only.
   - Content rating questionnaire, target audience (13+) and the "no ads" declaration.
   - Exact alarms: `SCHEDULE_EXACT_ALARM` is used for episode alerts that the user turns on. The app falls back to a 10-minute window if the permission isn't granted.
2. **First upload by hand.** Play rejects API uploads until one bundle exists. Download `watchd-<version>.aab` from a Release workflow run (its artifacts) and upload it in Play Console.
3. **Service account.** In Google Cloud, create a service account, give it release permissions for the app in Play Console (Users and permissions), and add its JSON key as `PLAY_SERVICE_ACCOUNT_JSON`. From then on, each Release run also uploads to the chosen track (internal by default). Promote it in Play Console (internal → closed → production).
