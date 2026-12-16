# Changelog

All notable changes to Watchd are listed here. Versions follow [Semantic Versioning](https://semver.org). The Play Store "What's new" text for each release lives in `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`.

## [Unreleased]

## [0.1.0] - versionCode 1

First release.

### Added

- Trakt sign-in through a Custom Tab, with token refresh.
- Continue watching: an Upcoming row with countdowns, then the next episode of every followed show. Tick to mark watched.
- Movies and TV: trending, search, discover filters, title pages with trailers, where to watch, cast, seasons and a rating graph.
- Episode pages with Trakt comments, spoiler-blurred until watched. Report on trakt.tv and a local block list.
- Anime tab on AniList: seasonal charts, airing schedule, details, characters, score graphs, tags and reviews. AniList-to-Trakt mapping via Fribb/anime-lists.
- Stats: hours watched, monthly and yearly graphs, streaks and a year in review.
- Export to Letterboxd CSV, MAL XML and Trakt JSON. Import from Letterboxd and MAL or AniList. Settings backup and restore.
- Background sync with WorkManager on the chosen fetch interval.
- New-episode alerts at air time, using exact alarms when allowed.
- Six Glance widgets: Next up, Upcoming, Countdown, Stats, Airing today and Poster pick.
- Wallpapers from TMDB and AniList images: set or save to the gallery.
- 12 share-image templates in story and square format, rendered at 1080 px.
- Website with privacy policy, terms and credits.
