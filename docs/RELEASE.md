# Releasing Watchd

## One-time setup

1. **Upload key.** Create a keystore and keep it out of the repo:

   ```sh
   keytool -genkeypair -v -keystore watchd-upload.jks -alias watchd -keyalg RSA -keysize 4096 -validity 10000
   ```

   Enrol in Play App Signing, so this is only the upload key.

2. **Play Console.** Create the app with package `in.thecodingant.watchd`. Fill in:
   - The store listing, from `fastlane/metadata/android/en-US/` (see `fastlane/README.md`).
   - Privacy policy URL: https://nitesh000.github.io/watchd/privacy.html
   - Data safety: no data collected or shared by the developer. Trakt, TMDB and AniList requests go straight from the device to those services. Trakt tokens are stored on the device only.
   - Content rating questionnaire, target audience (13+) and the "no ads" declaration.
   - Exact alarms: `SCHEDULE_EXACT_ALARM` is used for episode alerts that the user turns on. The app falls back to a 10-minute window if the permission isn't granted. Declare it as "Calendar/alarm" style user-facing notifications if Play asks.

3. **First upload by hand.** Play needs the first bundle uploaded in Play Console before the API can upload. Build it locally:

   ```sh
   WATCHD_KEYSTORE_FILE=watchd-upload.jks WATCHD_KEYSTORE_PASSWORD=... \
   WATCHD_KEY_ALIAS=watchd WATCHD_KEY_PASSWORD=... \
   ./gradlew bundleRelease
   ```

4. **Service account.** In Google Cloud, create a service account, give it release permissions for the app in Play Console (Users and permissions), and download its JSON key.

5. **GitHub secrets.** Add these to a `play-store` environment in the repo settings:

   | Secret | Value |
   | --- | --- |
   | `WATCHD_KEYSTORE_BASE64` | `base64 -w0 watchd-upload.jks` |
   | `WATCHD_KEYSTORE_PASSWORD`, `WATCHD_KEY_ALIAS`, `WATCHD_KEY_PASSWORD` | From step 1 |
   | `TMDB_READ_TOKEN`, `TRAKT_CLIENT_ID`, `TRAKT_CLIENT_SECRET` | The production API keys |
   | `PLAY_SERVICE_ACCOUNT_JSON` | The JSON key from step 4 |

6. **Website.** In repo settings → Pages, set the source to "GitHub Actions". The `Website` workflow deploys `website/` on every push that changes it.

## Every release

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add a section to `CHANGELOG.md` and write `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` (500 characters or fewer).
3. Run the full check and a release build:

   ```sh
   ./gradlew ktlintCheck detekt testDebugUnitTest assembleDebug lintDebug
   ./gradlew assembleRelease   # R8 on; signs with the debug key if no keystore is set
   ```

4. Install the release APK on a device and smoke-test it: sign in, mark an episode watched, open an anime page, run Sync now, add a widget and share an image.
5. Tag and push: `git tag v0.1.0 && git push origin v0.1.0`. The `Release` workflow builds the bundle and uploads it to the internal track.
6. Promote it in Play Console (internal → closed → production), or run the workflow by hand with another track.
