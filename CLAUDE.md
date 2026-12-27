# Watchd: notes for coding agents

Read `docs/PLAN.md` for the product plan and `docs/ARCHITECTURE.md` for the structure.

## Build

- JDK 21, Android SDK with `platforms;android-37.2` (`compileSdk = release(37) { minorApiLevel = 2 }`).
- Cloud sessions: the SDK isn't preinstalled. Install the command-line tools into `/opt/android-sdk`, then `sdkmanager "platform-tools" "platforms;android-37.2"`, and write `sdk.dir=/opt/android-sdk` to `local.properties`.
- Check everything: `./gradlew ktlintCheck detekt testDebugUnitTest assembleDebug lintDebug` (CI runs lint too).
- Auto-format: `./gradlew ktlintFormat`.
- Screenshots (Roborazzi + Robolectric native graphics): `./gradlew recordRoborazziDebug -Pscreenshots --tests "app.watchd.screenshots.*"` writes `app/screenshots/*.png` (git-ignored). Without `-Pscreenshots` those tests are skipped. Real AniList covers load from `app/src/test/resources/screenshots/images/<sha1 of url>.jpg` when present (kept out of git); otherwise posters are gradients.
- If Maven Central answers 429 for `org.robolectric:nativeruntime-dist-compat`, fetch it through Google's mirror `https://maven-central.storage-download.googleapis.com/maven2/` with a local `~/.gradle/init.d` script, not a project change.

## Conventions

- AGP 9 with built-in Kotlin. Don't apply `org.jetbrains.kotlin.android`.
- Kotlin is pinned to 2.4.x because Hilt 2.61 can't read Kotlin 2.5 metadata yet.
- Detekt 2.0 (`dev.detekt`) with compose-rules. Composables take `modifier: Modifier = Modifier`.
- Application ID `in.thecodingant.watchd`. The Kotlin package and namespace is `app.watchd`, because `in` is a Kotlin keyword.
- Every user-facing string goes in `strings.xml`. Use plurals for counts.
- Use skeletons (`SkeletonBox`, `PosterSkeleton`), never spinners.
- Icons come from `Symbols` and `TagSymbols` (generated Material Symbols Rounded vectors), not material-icons-extended, and never emojis.
- Buttons pass `shapes = ButtonDefaults.shapes()` (or `IconButtonDefaults.shapes()`) so they morph when pressed. Segmented choices use `PillToggle`.
- Snackbars use `WatchdSnackbarHost` and `SnackbarHostState.show(message, tone, action)`.
- Charts use `BarChart` (one hue, tap a bar for its value, all values in the semantics description).
- Composables read the locale with `currentLocale()`, never `Locale.getDefault()` (Compose lint).
- Full-bleed screens use `contentWindowInsets = WindowInsets(0)` and still apply the Scaffold padding.
- Trakt sign-in uses PKCE: only `TRAKT_CLIENT_ID` is required; a client secret is optional. All OAuth calls go to `auth.trakt.tv`, never the API host. The redirect is `watchd://auth/trakt` by default; Production builds set `TRAKT_REDIRECT_URI` to the verified App Link `https://watchd.thecodingant.in/auth/trakt` (`website/.well-known/assetlinks.json` holds the release cert); `website/auth/trakt.html` forwards to `watchd://auth/trakt` for builds that link doesn't verify for. Keep `actions/upload-pages-artifact` on v3: v4 drops dotfiles such as `.well-known`.
- AniList sign-in uses the implicit grant: only `ANILIST_CLIENT_ID`. The token lives in its own `anilist_auth` DataStore (excluded from backups) and is sent on every AniList request when present; a 401 retries signed out and marks the sign-in expired. Expired Trakt or AniList sign-ins (refused refresh, 401, or past expiry) set an `expired` flag in their auth DataStore; `SignInExpiredPrompt` in `WatchdRoot` asks the user to sign in again. A Trakt refresh that fails on the network keeps the session.
- Anime can be turned off (Settings › Content › Anime & manga, `UserSettings.animeEnabled`, `LocalDisplayPrefs.current.anime`). Off, `AniListAuthStore` reports signed out (the token stays saved), so AniList-backed features hide themselves; anime-only entry points that work signed out (tab, search scopes, Continue filter, MAL import) check the flag. New anime UI must do the same.
- Background work goes through `SyncWorker`. Add post-sync work as a `SyncHook` multibinding.
- Crash safety: `app/src/test/java/app/watchd/stress/LayoutStressTest.kt` runs with every build. It lays shared controls out at 280–600 dp, 1×–2× text and 0–99,999 counts, then taps through them. A new shared control (or one in a lazy grid/list) goes in there, and every crash a user reports gets its case added before the fix. Lazy keys must be unique (`distinctBy` paged data). Spring-animated sizes and corners overshoot, so clamp them at 0. Material `ButtonGroup` throws when given an exact width and its buttons don't fit, so `PillToggle` drops the min width (`noMinWidth`) and caps the selected button instead.
- Crash reports from users are R8-obfuscated. Each release attaches `watchd-<version>-mapping.txt`. Decode with `retrace --partition-map` (local `minifyReleaseWithR8` output) or `retrace mapping.txt trace.txt`.

## Progress (build order from the plan)

- [x] 1. Project setup: theme, app shell, network layer, CI, repo docs
- [x] 2. Trakt sign-in and Continue watching (OAuth via Custom Tab, token refresh, Room cache)
- [x] 3. Movies & TV browse, filters, search, title pages (seasons → episode pages come in 4)
- [x] 4. Episode pages and comments with spoiler blur (report via trakt.tv, local block list)
- [x] 5. Anime tab details and the AniList-to-Trakt mapping
- [x] 6. Settings: stats graphs, year in review, export/import (Letterboxd, MAL, Trakt JSON), settings backup, blocked users, WorkManager sync on the fetch interval
- [x] 7. Alerts (exact alarms from the Trakt calendar), 6 Glance widgets, wallpapers (set or save)
- [x] 8. Share-image templates (12, story/square, captured at 1080 px via GraphicsLayer, FileProvider share)
- [x] 9. Website (`website/`, GitHub Pages), store listing (`fastlane/metadata`, graphics from `store/` via the Store graphics workflow, with real posters), `docs/RELEASE.md`, `CHANGELOG.md`

## Not done yet

- Play Store: releases go to GitHub Releases as a signed APK and AAB for now. The Play upload runs only once `PLAY_SERVICE_ACCOUNT_JSON` is set (`docs/RELEASE.md`).
- No baseline profile module yet. The release build only ships the library baseline profiles.
