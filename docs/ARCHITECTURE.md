# Architecture

## Overview

Watchd is offline-first and has no backend. Each screen reads from a repository, and each repository combines remote APIs with a local cache.

```
Compose UI  ──▶  ViewModel (StateFlow<UiState>)  ──▶  Repository  ──▶  Retrofit API (TMDB / Trakt / AniList)
                                                          └──────▶  Room cache, DataStore
```

- **UI:** Jetpack Compose with Material 3 Expressive (`MaterialExpressiveTheme`, `MotionScheme.expressive()`). `NavigationSuiteScaffold` switches between a bottom bar, a navigation rail and a drawer based on window size.
- **State:** each ViewModel exposes one `StateFlow` of an immutable UI state. Loading states render skeletons.
- **DI:** Hilt. Modules live in `core/di`.
- **Networking:** one shared `OkHttpClient` with an HTTP cache and a 429 retry interceptor. Each service gets a derived client with its own auth interceptor.
  - **TMDB:** v3 endpoints with a v4 bearer read token.
  - **Trakt:** v2 with the `trakt-api-key` header, plus the user's OAuth bearer token when signed in.
  - **AniList:** GraphQL over a single POST endpoint. Root fields are aliased to lowercase.
- **Anime mapping:** AniList has one entry per season or cour; Trakt and TMDB have one show with seasons. `AnimeMappingRepository` downloads Fribb's `anime-list-full.json` (streamed, not held in memory), stores AniList → TMDB id, season and episode offset in Room, and refreshes it weekly. A failed refresh keeps the old cache. TMDB episode = AniList episode + offset.
- **Images:** a Coil 3 singleton that shares the OkHttp client, with a 250 MB disk cache.
- **Settings:** a Preferences DataStore (`settings`). Trakt tokens live in a separate DataStore (`auth`) that is excluded from backups.

## Time

All service times are UTC. Convert to the device zone only at the UI edge. `Countdown` is deliberately coarse ("in 3 h") because widgets refresh at most every ~30 minutes.

## Secrets

The TMDB token and the Trakt client ID and secret are injected as `BuildConfig` fields from `local.properties`, or from environment variables in CI. They're never committed.

## Background work

- **Sync:** `SyncWorker` (WorkManager with Hilt) runs on the user's fetch interval, Wi-Fi only if they chose that. It refreshes Trakt progress, the calendar, the watchlist and history, and the anime mapping, then runs every `SyncHook`.
- **Alerts:** `AlertScheduler` is a `SyncHook`. It sets one `AlarmManager` alarm per airing in the next 14 days, exact when the user allows it, otherwise within a 10-minute window. `AlertReceiver` posts the notification, and `BootReceiver` reschedules after a reboot or an app update. Times come from the Trakt calendar, so alerts land at air time even with a weekly fetch.
- **Widgets:** six Glance widgets read the Room cache through `WidgetEntryPoint`. `WidgetUpdater` (a `SyncHook`) refreshes them after each sync, and the system refreshes them every 30 minutes. Notifications and widgets open screens through `DeepLink`, which `MainActivity` forwards to `WatchdRoot`.

## Planned additions

| Feature | Library |
| --- | --- |
| Startup performance | Baseline Profiles and Macrobenchmark module |
| Screenshot tests | Roborazzi |
