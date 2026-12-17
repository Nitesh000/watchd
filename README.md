# Watchd

Watchd (with a lowercase **d**, so it reads as "watched") is a native Android app for tracking movies, TV episodes and anime. It uses [Trakt](https://trakt.tv), [TMDB](https://www.themoviedb.org) and [AniList](https://anilist.co) directly and has **no backend of its own**. It is non-commercial and open source.

> **Status:** 0.3.0 is out on GitHub Releases; the Play Store listing is next. Website: [watchd.thecodingant.in](https://watchd.thecodingant.in/).

## Features

- **Continue watching:** an *Upcoming* row with countdowns, then the next episode of every show you follow. Tick to mark watched.
- **Movies & TV:** trending, search, discover by genre, language, country and rating. Title pages show trailers, where to watch, a rating graph and comments.
- **Anime:** a separate tab built on AniList, with seasonal charts, a weekly airing schedule, countdowns, characters, studios, score graphs and reviews. Mapped titles open their Trakt episodes and comments.
- **Comments:** Trakt comments are spoiler-blurred until you've watched the title.
- **Stats:** hours watched, plus monthly and yearly graphs and a year in review.
- **Alerts:** local notifications at each episode's exact air time.
- **Widgets:** next up, upcoming this week, countdown, stats, airing today and poster pick.
- **Share images:** 12 templates (Hero, Minimal, Ticket, Polaroid, Magazine, Neon, Split, Stats, VHS, Receipt, Glass, Big score) in story or square format, with your own rating. They're made on the device and shared as PNG.
- **Wallpapers:** full-resolution TMDB backdrops and posters, and AniList banners and covers. Set them as wallpaper or save them to the gallery.
- **Export and import:** Letterboxd CSV for movies, MAL XML for anime, Trakt JSON for TV. Import from Letterboxd and MAL or AniList. Back up and restore settings.

### Design

The app uses Material 3 Expressive throughout:

- **Theming:** dynamic color, light, dark and AMOLED-black themes, and a themed monochrome icon.
- **Motion:** edge-to-edge layout, shared-element transitions, spring motion and predictive back.
- **Loading and lists:** skeleton loaders instead of spinners, haptics, and 120 Hz-friendly lists.
- **Adaptive layouts:** phone, tablet and foldable.

## Building

Requirements: JDK 21 and the Android SDK (compile SDK 37.2).

1. Clone the repo.
2. Create `local.properties` in the project root:

   ```properties
   sdk.dir=/path/to/Android/sdk

   # https://www.themoviedb.org/settings/api  ("API Read Access Token")
   TMDB_READ_TOKEN=...

   # https://app.trakt.tv/apps  (redirect URIs: https://watchd.thecodingant.in/auth/trakt and watchd://auth/trakt)
   # Sign-in uses PKCE, so only the client ID is needed.
   TRAKT_CLIENT_ID=...
   # TRAKT_CLIENT_SECRET=...   (optional: only for Trakt apps that were issued a secret)

   # https://anilist.co/settings/developer  (redirect URL: watchd://auth/anilist)
   # Only for AniList sign-in and list sync; browsing AniList needs no key.
   ANILIST_CLIENT_ID=...
   ```

   All keys are optional for a debug build. Screens that need a missing key say so.

3. Build and check:

   ```sh
   ./gradlew assembleDebug          # build
   ./gradlew testDebugUnitTest      # unit tests
   ./gradlew ktlintCheck detekt     # lint
   ./gradlew ktlintFormat           # auto-format
   ```

## Architecture

The app is a single `:app` module, organised by layer and feature under `app.watchd`:

| Package | What's in it |
| --- | --- |
| `core/designsystem` | Theme (Material 3 Expressive, dynamic color, AMOLED) and shared components (skeletons, posters) |
| `core/network` | Retrofit APIs and DTOs for TMDB, Trakt and AniList (GraphQL) |
| `core/data` | Repositories, settings (DataStore) and Trakt auth storage |
| `core/common` | Pure Kotlin utilities (countdowns, anime seasons) |
| `core/di` | Hilt modules |
| `feature/*` | One package per tab: screen and ViewModel |
| `navigation` | Type-safe routes and the adaptive app shell |

Stack: Kotlin, Jetpack Compose, Hilt, coroutines and Flow, Navigation Compose, Retrofit, OkHttp, kotlinx.serialization, Coil 3 and DataStore. Room, Paging 3, WorkManager and Glance come in with their features.

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for more.

Other folders:

| Folder | What's in it |
| --- | --- |
| `website/` | The static site (home, privacy, terms, credits), deployed to GitHub Pages by `.github/workflows/pages.yml` |
| `fastlane/metadata/` | Play Store listing text, icon and feature graphic (see [`fastlane/README.md`](fastlane/README.md)) |
| `store/` | HTML sources for the store graphics; `node store/render.js` re-renders them |

Releasing is covered in [`docs/RELEASE.md`](docs/RELEASE.md), and changes are listed in [`CHANGELOG.md`](CHANGELOG.md).

## Roadmap

The full plan is in [`docs/PLAN.md`](docs/PLAN.md).

1. ✅ Project setup: Compose, Material 3 Expressive theme, CI and PR checks
2. ✅ Trakt sign-in and the Continue watching tab
3. ✅ Movies & TV: browse, filters, search and title pages
4. ✅ Episode pages and comments with the spoiler blur
5. ✅ Anime tab on AniList, plus the AniList-to-Trakt mapping
6. ✅ Settings: stats graphs, export and fetch interval
7. ✅ Alerts, widgets and wallpapers
8. ✅ Share-image templates
9. ✅ Website, store assets and release prep (the Play upload itself needs the signing and Play secrets; see [`docs/RELEASE.md`](docs/RELEASE.md))

## Credits

- Movie and TV metadata and images come from [TMDB](https://www.themoviedb.org). *This product uses the TMDB API but is not endorsed or certified by TMDB.*
- Tracking, comments, ratings and stats come from [Trakt](https://trakt.tv). *Watchd uses Trakt but is not endorsed or certified by Trakt.*
- Anime data comes from [AniList](https://anilist.co).
- Anime-to-TMDB episode mapping comes from [Fribb/anime-lists](https://github.com/Fribb/anime-lists). The app downloads it at runtime and doesn't bundle it.
- Streaming availability comes from [JustWatch](https://www.justwatch.com), via TMDB.

## License

[Apache License 2.0](LICENSE)
