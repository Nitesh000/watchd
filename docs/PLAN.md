# Watchd plan

Watchd is a native Android app for tracking movies, TV episodes and anime. It's built on Trakt, TMDB and AniList with no backend of its own, it's non-commercial, and it's aimed at a public Play Store release.

## Design first

The top priority is a smooth, modern, interactive UI in Material 3 Expressive.

- **Motion:** shared-element transitions from poster to title page, spring animations, predictive back.
- **Look:** dynamic color (Material You), light, dark and AMOLED black themes, edge-to-edge, themed monochrome icon.
- **Feel:** haptics on tick and like, skeleton loaders instead of spinners, swipe to mark watched.
- **Speed:** 120 Hz smooth scrolling, baseline profiles for fast startup, image caching, no jank on long lists.
- **Adaptive:** phones, tablets and foldables, portrait and landscape.

## Decisions

- **Stack:** Kotlin, Jetpack Compose, Material 3 Expressive.
- **Backend:** none. The app talks to Trakt, TMDB and AniList directly.
- **Layout:** movies and TV series share one place. Anime gets its own tab with its own UI, built on AniList.

## Tabs

1. **Continue watching:** an Upcoming row at the top with the next few airings and a countdown, then the next episode of each series you follow and your planned list. Tick to mark watched.
2. **Movies and TV:** browse, search, category, tags, genre, language, country, sort by rating and more.
3. **Anime:** AniList-based, with seasons, airing countdowns, characters and studios.
4. **Settings:** export, Trakt account, new-episode alerts, fetch interval, watched hours, monthly and yearly graphs.

## Title pages

- **Movies:** details, trailers, where to watch, rating graph, comments.
- **TV series:** the same, down to each episode.
- **Comments:** shown freely once you've watched it, otherwise blurred with a spoiler warning. Post, like and reply.
- **Finished it:** a locally made share image, picked from 10 to 20 templates.

## What each service gives

### Trakt (movies and TV)

- **Progress:** each show's next unwatched episode, for Continue watching.
- **Calendar:** upcoming episodes of followed shows, for alerts.
- **Comments:** replies, likes and a spoiler flag that drives the blur. No dislikes.
- **Ratings:** a 1 to 10 breakdown per movie, show and episode, for the rating graph.
- **Stats:** minutes watched and counts, for the watched-hours graphs.
- **Check-in and scrobble:** mark something as watching now.
- **Lists:** personal lists, popular public lists, trending, anticipated, recommendations.
- **Anime episodes:** most anime is on Trakt as a TV show, so anime episodes can take Trakt comments. This needs a mapping file from AniList entries to Trakt episodes, since AniList splits seasons into separate entries.

### TMDB (details)

- **Discover:** filter by genre, language, country, year, runtime and rating, with sorting.
- **Where to watch:** streaming providers by country, from JustWatch. Credit JustWatch in the app.
- **Videos:** trailers and teasers as YouTube links.
- **Also:** cast and crew, keywords as tags, similar titles, collections (a whole movie series), age ratings.

### AniList (anime tab)

- **Airing schedule:** the next episode with a countdown, for anime alerts.
- **Seasonal charts:** browse by season, such as Winter 2027.
- **Score and status breakdown:** a ready-made rating graph.
- **Reviews:** with up and down votes, the one place dislikes exist.
- **Anime extras:** characters, voice actors, studios, sequels and prequels, spoiler-marked tags, streaming links.
- **Comments:** forum threads per show only, no per-episode comments.

## Updates and alerts

- **Fetch interval:** the user picks 6, 8, 12 or 24 hours, 2 days or weekly, plus a Wi-Fi only switch. It covers followed shows, anime and movies.
- **On-time alerts:** each fetch reads exact air times from Trakt and AniList and schedules a local alert for when the episode airs, so alerts land on time even with a weekly fetch.
- **Local time:** both services give times in UTC. The app shows every date and time in the phone's own time zone.

## Widgets

Built with Jetpack Glance. Android refreshes widgets about every 30 minutes at most, so countdowns read "in 3 h" rather than ticking live.

1. **Next up:** the next episode of one show, with a tick to mark it watched.
2. **Upcoming this week:** airings with local date and time.
3. **Countdown:** a big "in 2 days" for one show or anime you pick.
4. **Watch stats:** hours this month, titles finished, current streak.
5. **Airing today:** anime and episodes coming out today.
6. **Poster pick:** a rotating poster from your watchlist that opens the title. It doubles as a what-to-watch-tonight pick.

## Wallpapers

- High-res TMDB backdrops and AniList banners on each title page.
- Save to gallery, or set as home or lock screen wallpaper in one tap.

## Export

- **Movies:** Letterboxd CSV.
- **Anime:** MAL XML, which AniList and MyAnimeList both import.
- **TV:** Trakt's JSON.

## Limits without a backend

- Trakt comments have likes but no dislikes.
- Alerts come from a background check every few hours, so they can lag. Trakt can't push to phones.
- Trakt sign-in ships the app's client secret inside the APK. Most open-source Trakt apps accept this.

## Play Store release

All store assets are generated here, aiming for a public Play Store release.

- Feature graphic: 1024 x 500.
- Phone screenshots: a set per key screen (Continue watching, title page, anime tab, stats, widgets).
- Promo video: a short app walkthrough.
- Store listing: title, short and full description, app icon.

## CI/CD and testing

- **CI/CD:** GitHub Actions builds, signs and uploads releases to the Play Store.
- **PR checks:** lint (ktlint, detekt), unit tests and a build on every pull request.
- **Issues:** templates for bugs and feature requests.
- **Device checks:** emulator runs across Android versions and screen sizes.
- **End-to-end tests:** UI flows from sign-in to marking an episode watched.

## Website

Hosted on GitHub Pages.

- **Landing page:** what the app does, screenshots, Play Store link.
- **Privacy policy:** required by the Play Store. It covers Trakt sign-in, data kept on the phone, and the TMDB, Trakt and AniList services.
- **Terms of use.**
- **Credits:** TMDB, Trakt, AniList and JustWatch attribution.

## GitHub repo

- README: features, screenshots, build steps.
- SECURITY.md: how to report a vulnerability.
- CONTRIBUTING.md and a code of conduct.
- License.
- Wiki: architecture, setup and feature docs.
- Issue and PR templates.

## Name

Watchd, with a lowercase d so it reads as "watched". Check the Play Store and trademarks before registering. Ruled out: Ledger (a crypto wallet brand), Episodic (taken), Nextup (too close to an existing tracker).

## More details

### Tracking

- Your own ratings (1 to 10), rewatch tracking, hide or drop a show, and a toggle for specials.
- Spoiler-safe mode: hide titles, thumbnails and descriptions of unwatched episodes.
- A calendar view of upcoming airings, and a year-in-review screen.
- Browse and search without signing in. Sign in only to track.
- Universal search with recent searches and voice search.

### Import and backup

- Import from Letterboxd CSV, MAL XML and TV Time exports.
- Back up and restore app settings.

### Architecture

- MVVM or MVI, Hilt, Kotlin coroutines and Flow, Navigation Compose.
- Retrofit or Ktor, Room for the offline cache, DataStore for settings, Coil for images, Paging 3 for long lists, WorkManager for fetches.
- Offline-first: show cached data, sync when online, retry with backoff on rate limits, refresh Trakt tokens.

### Comments and Play Store policy

- Comments are user-generated content, so the Play Store expects a way to report a comment and to block or mute a user. Blocked users are hidden locally.
- A toggle to hide adult titles.

### Privacy and quality

- No tracking by default. Crash reports are opt-in only.
- The Play Store data safety form and content rating.
- Accessibility: TalkBack labels, large fonts, good contrast.
- Languages: strings ready for translation.
- Screenshot tests (Roborazzi) and Macrobenchmark startup and scroll tests in CI.

### Polish

- Deep links and share links to titles, app shortcuts, in-app update prompt, in-app review prompt, changelog screen.
- The TMDB logo and attribution, as their terms require.

## Build order

1. Project setup: Kotlin, Compose, Material 3 Expressive theme, CI and PR checks.
2. Trakt sign-in and the Continue watching tab with the Upcoming row.
3. Movies and TV: browse, filters, search and title pages with trailers and where to watch.
4. Episode pages and comments with the spoiler blur.
5. Anime tab on AniList, plus the AniList-to-Trakt episode mapping.
6. Settings: stats graphs, export, fetch interval.
7. Alerts, widgets and wallpapers.
8. Share-image templates.
9. Website, repo docs, store assets, then the first Play Store release.

## Still open

- **Anime account:** sign in to AniList as well, or track anime through Trakt and use AniList for details only.
- **Offline:** how long cached posters, details and episode lists last before refreshing.
- **First release:** the smallest version worth putting on the Play Store.
- ~~**License:**~~ Apache 2.0 for now (easy to change before the first release).
- ~~**Package name:**~~ `in.thecodingant.watchd` (application ID); Kotlin code lives in `app.watchd`.
