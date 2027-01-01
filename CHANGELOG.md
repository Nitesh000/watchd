# Changelog

All notable changes to Watchd are listed here. Versions follow [Semantic Versioning](https://semver.org). The Play Store "What's new" text for each release lives in `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`.

## [Unreleased]

## [0.6.26] - versionCode 38

### Fixed
- After an expired sign-in, signing in again left Profile showing only the Watchlist: the history cleared on sign-out wasn't fetched again until the next scheduled sync. Signing in to Trakt or AniList now syncs straight away.
- Stats: big numbers (days of anime, episodes) no longer end in "…", and charts with only a few bars (a 1–5 score scale) show bars rather than blocks.

### Added
- Settings › Data › Automatic backups › Keep: Last 5 (as before), 1 week, 1 month, 3 months or Forever. Older automatic backups are deleted after each new one; the newest is always kept, and other files in the folder are never touched.

### Changed
- Stats is organised into Movies & TV, Anime and Manga, switched at the top. Each opens with its headline number, then its figures two to a row, then charts grouped under Over time, What you like, Scores and years, and Studios and people.

## [0.6.25] - versionCode 37

### Added
- Settings › Appearance › Filter buttons: choose how wide the selected option of a filter is. Steady (the default) keeps it as wide as the longest option, so the row never shifts. Fit the label makes it only as wide as its own name. A live row under the choice shows the difference.

## [0.6.24] - versionCode 36

### Fixed
- The selected option in segmented toggles (Continue's filter, the Watchlist's lists and kinds) is centred again. 0.6.23 gave its label a fixed width, which pushed short labels such as "Anime" to the left.

### Changed
- The bottom bar's icons are used everywhere they mean the same thing: the TV for Movies & TV and shows, the tomoe for anime. That covers Continue's filter, the Watchlist's kinds, the Anime/Manga switch, the Movies/TV switch, your library and Profile's AniList lists button.

## [0.6.23] - versionCode 35

### Fixed
- The Watchlist page could crash on narrower phones, or with big numbers or large text: the list toggle at the top didn't fit, and Material's button group threw instead of making room. Every segmented toggle in the app is fixed. The selected button now takes the room the others leave and its label shrinks to fit, so options never hide in a menu.

### Changed
- Bottom bar icons animate themselves when you pick a tab: the play button slides into its circle, the TV drops in and its screen switches on, the tomoe swirl into place, and the profile's shoulders rise as the head bobs up. They stay still with motion turned off.

### Behind the scenes
- A layout stress test runs on every build. It tries the shared controls at phone widths from 280 to 600 dp, text up to 200% and counts up to 99,999, so this kind of crash fails a test before release. Releases also include the file that decodes crash reports.

## [0.6.22] - versionCode 34

Crash fixes, the right list for shows you're watching, and a proper list button.

### Fixed
- The airing schedule could crash after scrolling up and down: AniList sometimes sent the same airing on two pages, and the list can't hold one twice. Pages now come in a fixed order and repeats are dropped.
- Scrolling the watchlist row on Continue could crash once two titles you'd added yourself were on screen together.
- Shows you're part way through no longer show as Planning because they're on your Trakt watchlist. 0.6.20 put watched titles on that list with recent dates, and those beat your watch history; now a play always moves a title brought in from Trakt on to Watching or Completed. Lists you chose yourself stay as they are.
- Profile › Watchlist shows your lists, not an old copy of the Trakt watchlist.
- The schedule header's corners can no longer spring below zero.

### Changed
- The list button on title pages is a Material 3 Expressive menu button: tonal like Mark all watched beside it, the same size, with the list's icon and a chevron. Button labels shrink to fit rather than being cut off.
- "Offer to share crash details" (Settings › Privacy) now works: after a crash, Watchd asks once whether to share what went wrong, through the share sheet. Nothing is sent unless you choose to.

## [0.6.21] - versionCode 33

Your own lists for movies and shows, Restore from backup, and Export everything.

- Movies and shows get lists like AniList's: Planning, Watching, Completed, Paused and Dropped. They're kept on your phone with no limit, and the Watchlist page has a tab for each. Watching something moves it to Watching, finishing it moves it to Completed, and you can set any status from a title's page or the long-press sheet.
- The Trakt watchlist now only holds what you're watching. Completed and dropped titles come off it, and if Trakt's free watchlist is full, the Watchlist page says so and your lists here carry on.
- Restore from backup (Settings › Data) reads the automatic backups this version and 0.6.20 make, including the older watchd-trakt files. It shows what's missing before changing anything, then brings back only that: watchlist titles, watch history and ratings on Trakt, AniList entries and settings. Running it twice adds nothing twice.
- Back up everything: one file with your lists, settings, Trakt history, ratings and watchlist, and AniList lists. Automatic backups now write this file, and a backup cut off halfway is never kept.
- Export everything: a zip with the full backup plus files for Letterboxd (diary and watchlist), MyAnimeList (anime and manga, which AniList also imports), Trakt and spreadsheets. The README inside says which file goes where.
- Removed the setting that put watched titles on the Trakt watchlist, and its one-off sync button.

## [0.6.20] - versionCode 32

Round tab icons, unmark watched, full-list section pages, AniList profile editing and missing-episode reports.

- Edit your AniList profile from Settings › Accounts: about, title and name language, score format, profile colour, adult content, airing notifications and who can message you. Avatar, banner and the Trakt profile open their websites, since their APIs don't allow changing them.
- "Report missing episodes" on a season with no episodes or one that won't load: fix it on TMDB, or report an anime linked to the wrong show or season.
- Mark a movie or show as unwatched from its page, or from the long-press sheet, if you marked it by mistake.
- Long rows on title, anime and manga pages (trailers, cast, crew, studios, seasons, characters, more like this, relations, recommendations) get a small arrow that opens the whole list on its own page.
- New tab icons, all round and the same size: a play circle for Continue, the TV from the app logo for Movies & TV, three swirling tomoe for Anime, and a Profile icon that fills when selected.

## [0.6.19] - versionCode 31

Trending banner opens on the first tap.

### Fixed
- The trending banner on the Movies & TV, Anime and Manga homes opens on the first tap. Before, a tap while the carousel was still easing into place only stopped it, so it took two.

## [0.6.18] - versionCode 30

Search and sort on person, studio and company pages.

### Added
- Search and sort on person, studio, company and network pages, folded into two small icons next to the list's heading. Sort by newest, oldest, most popular or top rated (person pages: title A to Z instead of popular). Search on studio and company pages reads ahead a few pages at a time, up to 40 pages, to stay inside TMDB's and AniList's rate limits.

### Changed
- "Nothing matches" states show a search icon instead of the offline one.

## [0.6.17] - versionCode 29

AniList progress on anime episode pages, AniList and Trakt sync, watchlist tools.

### Added
- Settings › Sync › "Sync AniList and Trakt": adds the anime episodes your AniList progress covers to your Trakt history (dated to when they aired), and catches AniList up with Trakt. Nothing is removed. It uses one AniList request for your list, one Trakt request per 500 episodes, and AniList updates go 25 to a request, so it stays well inside both rate limits.
- Settings › Sync › "Add watched titles to your watchlist": puts every movie and show you've already watched on your Trakt watchlist, 100 to a request.

### Changed
- Imports (Letterboxd, MAL, Bingers) follow "Add what you watch to your watchlist" like marking titles watched in the app does.
- Raising AniList progress from Trakt after a sync now batches the updates into one request instead of one per title.

### Fixed
- Episodes you tracked on AniList show as watched on the episode list and episode pages opened from an anime, and ticking an episode there updates your AniList progress too. The anime page picks up the new progress when you come back.

## [0.6.16] - versionCode 28

Centred cast and character names.

### Fixed
- Cast, anime character and story names that wrap or get cut off are centred under the photo like the rest, instead of sliding to the left.

## [0.6.15] - versionCode 27

Newest work first on people, studio and company pages.

### Changed
- A person's, studio's or company's other work is listed newest first, with announced titles that have no date yet at the top. Known for still shows their most popular work. Cancelled anime are left out.

## [0.6.14] - versionCode 26

Tidier title pages: connected action buttons, no gap under the title, Show more on descriptions, studio details.

### Added
- Studios and networks sit in one horizontal row under "Made by", with a heading.
- Company and studio pages show a description; when TMDB has none, a short summary from Wikipedia, credited and linked.
- Long descriptions (title overviews, anime and manga descriptions, people's bios, profiles, companies) show "Show more" / "Show less".

### Changed
- Watchlist and Watched are one connected Expressive button group, the same on movie, show, anime and manga pages.

### Fixed
- The empty strip between a title's name and its buttons is gone, on title, anime and manga pages.

## [0.6.13] - versionCode 25

Fixes for 0.6.12: compact tags, trailers in YouTube.

### Added
- Tap a movie or show genre to browse that genre.

### Fixed
- Tappable tags and genres went double height in 0.6.12; they're compact again.
- The first letters of "Progress" and the episode count on the AniList card were cut off by the rounded highlight.
- Trailers open straight in YouTube. The in-app player still played some trailers as a black screen with sound, so it and its setting are gone.

## [0.6.12] - versionCode 24

AniList reviews, an anime off switch and a working trailer player.

### Added
- "Made by" on movie, show and anime pages: the director, creators, writers and composer (for anime: director, original creator, series composition, character design, music), and the studios, producers, production companies and networks. Tap a person for their page, or a studio, company or network (Madhouse, Marvel Studios, HBO, Tencent) for everything else it made. Settings, Display, "Who made it" turns it off.
- Company, network and studio pages open with the logo, what and where it is, a short history, its parent company and its website. Anime studios get their logo from TMDB when the names match exactly.
- "Wrong info?" on "Made by", company and person pages: fix the details at the source (TMDB or AniList, which Watchd reads) or report an app problem on GitHub.
- Pull to refresh on every list page: home tabs, browse and shelves, person, history, calendar, schedule, lists, profile, community, discussions and reviews.
- @names in comment replies read as tags; tap one to open that person's profile (Trakt comments, AniList threads and community posts).

### Fixed
- The first letter of commenters' names and dates was cut off by the rounded highlight.

### Fixed
- Trailers showed a black picture with sound on some phones: the player now opens as its own full-screen screen instead of a pop-up, rotates to landscape in full screen, and pauses when you leave the app.

### Added
- Settings, Trailers: "Play trailers in Watchd" (on by default). Turn it off to open trailers in the YouTube app.
- Your AniList card: tap the progress ("Ep 15 of 52") to jump straight to any episode or chapter with a slider or by typing the number, instead of tapping + over and over.

- Settings, Content: "Anime & manga". Turn it off and Watchd is just for movies and TV: the Anime tab, anime and manga in search, the Continue filter, AniList Planning in the watchlist, anime in Calendar, Stats and Community, MyAnimeList import and export, and every AniList sign-in prompt go away. Your AniList sign-in stays saved for when you turn it back on.
- AniList reviews in the app: open a review to read it in full (spoilers hidden until you tap), vote it helpful or not, and write your own from the Reviews heading on an anime or manga page.
- Tap a tag on an anime or manga page to browse other titles with that tag.

### Fixed
- Trakt profiles no longer show 0 movies, shows, episodes and hours: Trakt only gives its totals to VIP members, so Watchd now counts them from what the person has watched.

### Changed
- Custom lists on the Your AniList card are a small button beside the status (with a count of the lists the title is on), opening a sheet to tick lists or make a new one, instead of a row of chips.

## [0.6.11] - versionCode 23

### Added
- Start a new AniList discussion thread from an anime or manga's Discussions page (signed in to AniList): a title, your post (Markdown and ~!spoilers!~ work) and the kind of thread. It opens once posted.
- Trailers play inside the app with YouTube's own player, full screen included. Anime pages show AniList's trailer too. A video whose uploader blocks embedding offers Open in YouTube instead.
- Signed in to AniList: heart characters on an anime or manga page and voice actors on their page, and vote recommendations up or down (tap again to take the vote back). Changes show straight away and undo themselves if AniList refuses.
- Stories in Community: a row of rings above the AniList feed for everyone you follow who posted or watched something in the last day, lit until you've seen them. Tap one for a full-screen story: each update plays for a few seconds; tap right or left to skip, hold to pause, swipe down to close. Like, reply, or open the anime or manga from a slide. A watch update's slide has the title's banner art as its backdrop (its cover, blurred, when there's no banner).

### Removed
- The watch streak (Profile, Stats, year in review and the Stats widget): a count of days said little about what you watched. The Stats widget shows episodes this month in its place, and the year in review shows episodes. The app no longer fetches AniList's per-day activity counts.

## [0.6.10] - versionCode 22

### Added
- Tap a commenter on any movie, show or episode page, or a reviewer on an anime or manga page, to open their profile in the app: their stats, what they've watched, their watchlist and lists (Trakt) or their anime, manga and activity (AniList), each item opening its page. A private Trakt profile still opens with their name and picture and says the rest is private.

### Fixed
- Year in review's longest streak counts AniList activity days too, like the current streak.

## [0.6.9] - versionCode 21

### Added
- Settings → Appearance → Animations: Off, Subtle or Bouncy. Subtle, the new default, uses calm springs and only a small squeeze of neighbouring buttons; Bouncy is the full Material 3 Expressive motion; Off drops the squeeze and the overshoot.

### Fixed
- Up next, This week and Today widgets scroll again, through every show and airing.
- AniList profiles open from reviews (they had no user id), still open when AniList refuses the full profile (falling back to the basic one), and a revoked AniList sign-in (AniList answers 400 "Invalid token") now retries signed out and asks you to sign in again. When a profile still can't load, the error says why.
- Anime / Manga and the other icon toggles no longer jump when you switch. The selected one still shows its label and the others their icon, but the row keeps the same total width and one smooth spring moves the widths.

## [0.6.8] - versionCode 20

### Added
- "Has all" or "Has any" once you include two or more tags, keywords or (on Movies and TV) genres. TMDB does both natively; AniList only matches all, so for "Has any" Watchd fetches each tag's list and merges them in your sort order, each title once.
- Advanced filters on the Movies, TV, Anime and Manga browse screens, folded under "Advanced" in the filter sheet (it opens by itself when any are set). Anime and manga: AniList's 400+ tags, searchable and grouped (tap once to include, twice to exclude), "tags must be central", source material, episode or chapter count, episode length, a release-year range, popularity, and "hide titles on my lists" when signed in. Movies and TV: TMDB keywords (search, then include or exclude), streaming services in your region with their logos (include or exclude), how it's offered (subscription, free, ads, rent, buy), runtime, a release-year range, vote count, and for TV the show's status and type. Only filters the APIs actually apply are offered.
- More sorts: Oldest, Title, Box office (movies), and for anime and manga Most episodes or chapters, Longest episodes, Recently updated and Recently added.
- Search's filter sheet has "More filters", which opens the full filters for movies, TV, anime or manga with your search filled in.
- Vibration strength in Settings → Appearance: Off, Light, Normal (your phone's touch feedback) or Strong, with a sample when you pick one. It applies to every haptic in the app, and "Vibrate on every tap" adds a light tick to buttons, cards and rows (never doubled with a control's own haptic).
- One watchlist for everything: your Trakt watchlist (movies and shows) and your AniList Planning lists (anime, and manga when the manga tab is on) together. It's the first row on Profile, always there (with a hint when empty), and opens a full page to filter by kind, sort by added, title or year, pull to refresh, remove with Undo, and add more from search. Changes from long-press quick actions and title pages show up straight away.
- Links in AniList discussions, status posts, replies and Trakt comments are tappable. Links to an anime, manga, movie or show open its page in the app; anything else asks first ("Open this link?" with the full address, Copy, and "Don't ask again" for that site).
- Pull to refresh on movie, show, season, episode, anime and manga pages, with the Expressive loading indicator. It reloads the details (skipping the cache) and your own watch state, rating and list entry.

### Changed
- All six widgets redesigned in the Material 3 Expressive style, and they update live. Up next lists as many shows as fit, each with its poster, a progress bar, episodes left and a big tick to mark it watched, plus a refresh button. This week and Today show date or time badges and countdown pills, with a button to the calendar. Countdown fills with the accent color and has an arrow to step through your next airings. Stats gives hours, finished titles and your streak their own colored tiles and opens Stats. Tonight's pick has a shuffle button and a scrim so the title reads on any poster.
- Widgets match the app's theme by default. Settings → Appearance → Home screen widgets lets you give them their own palette or wallpaper colors, light, dark or system mode, and a translucent background.
- Segmented toggles and the title page's action buttons are Expressive button groups: the button you press widens and squeezes its neighbours.
- Titles with no poster get a typeset stand-in (a tonal gradient picked per title, a big Expressive shape and the title's initial) instead of a large box with a film icon.
- Person pages use proper icons (cake, pin, flower, mic, heart) for birthday, birthplace and other facts instead of emoji.
- Airing schedule and calendar: scrolling down tucks the title and day strip away and docks the selected day as a pill in the top corner; scrolling up (or tapping the pill) brings the strip back, all on Expressive springs.
- "Where to watch" looks the same on movie, show and anime pages: tonal pills with the service's logo and name.

### Fixed
- The watch streak counts anime and manga too: a day with AniList activity (an episode watched, a chapter read, a list change) keeps it going, not just Trakt plays.
- Manga in the community feed and in people's lists open their page in the app instead of AniList's website.
- Airing schedule and calendar: the list no longer shows through the day strip. Once you scroll, a tonal surface with rounded bottom corners and a soft shadow springs in under the strip.
- Movie and show "Where to watch" logos open the service (its app when installed) on a search for the title, instead of TMDB's page. TMDB gives no direct links; services without a known search page open a web search for the title on that service.
- Cast and character names no longer get clipped by the rounded corners of their pressed highlight.

## [0.6.7] - versionCode 19

### Added
- Long-press any poster for shortcuts without opening its page. Movies and shows: add to or remove from the watchlist, mark watched (a show asks for a second tap before marking every aired episode), add to a list, share, open. Anime and manga: set the AniList status, log one more episode or chapter, share, open. Works on the homes, browse grids, search, similar titles, related anime, profile lists, Trakt lists, person credits and Up next's watchlist.

## [0.6.6] - versionCode 18

### Added
- Settings > Appearance > Progress lines: pick wavy, thick wavy, flat or thick flat (all Material 3 Expressive). Every progress line in the app follows it.
- The anime airing schedule covers two weeks; the second week loads when you open one of its days.

### Changed
- One search field everywhere, built on Material 3's search bar: a filled pill in the theme's colours with back, clear and the filter button inside it, and a one-line placeholder that ends in "…". Anime, manga, shelf pages ("This season", "Trending now"), movies and shows browse, Community and Search all use it.
- Browse pages lose the chip row above the results; the filter button's badge counts the filters set, and the sheet changes or resets them.
- Recent searches are a grouped list of rounded tiles with a tinted history badge, and an empty search shows a start screen.
- The anime schedule and the movies & TV calendar share one layout: a strip of day pills over the day's episodes, with the same rows.
- Softer corners everywhere: menus, text fields, thumbnails and the share preview are rounded, the wallpaper sheet's actions are a rounded group with a segmented Backdrop/Poster choice, and settings rows press with a rounded highlight instead of a square box.
- Share: the Story and Square choices use story and picture icons, and the Share button a send icon.
- The floating navigation slides back in on a spring at the end of a list instead of appearing at once.

### Fixed
- Sideways rows (trailers, cast, characters, reviews, library matches) no longer change height while you swipe, so the content below them stays put.
- Anime and manga browse could sit on loading placeholders: a cancelled request kept waiting out AniList's rate limit and held a connection the next search needed. Waits now stop on cancel, AniList gets its own connection pool, and a rate limit shows "The service is busy right now" with Retry.

## [0.6.5] - versionCode 17

### Changed
- One scroll behaviour for the app's chrome. The floating navigation slides away as you scroll down any tab and comes back when you scroll up or reach the end. Browse and search headers, search field included, do the same.
- Search gives the screen to results: type and sort moved into a filter sheet behind a button in the search field (with a count of filters set), and "In your library" is a single row of compact cards that scrolls with the results.

### Fixed
- A title without a poster showed its name twice; it now shows a themed placeholder.

## [0.6.4] - versionCode 16

### Changed

- Empty and error screens get a proper illustration: a little Watchd TV in your theme's colours, light or dark, with a short message. It shows wherever there's nothing to list yet, such as an empty watchlist, history, calendar, search, discussions, lists or a profile.

### Fixed

- A season with no episodes yet (like an announced next season) showed a blank page. It now says "No episodes yet", and the mark-all button is hidden until there are episodes.
- Add to list says when you don't have any lists yet, instead of showing nothing.

## [0.6.3] - versionCode 15

Trakt sign-in moves to Watchd's Production Trakt app. If you were signed in to Trakt, you may need to sign in once more.

### Fixed

- When your Trakt or AniList sign-in expires or is refused, Watchd now asks you to sign in again, from wherever you are in the app. If it happened during a background sync, you're asked the next time you open Watchd. Before, Trakt signed you out without a word and AniList quietly carried on signed out.
- A Trakt token refresh that fails because the network is down no longer signs you out; Watchd tries again later.

## [0.6.2] - versionCode 14

### Fixed

- The streaming service icons under "Where to watch" on anime pages (Netflix, HIDIVE, Crunchyroll and others) take your palette's accent colour instead of staying white, so they match the theme and show up on light themes.

## [0.6.1] - versionCode 13

A warmer look out of the box, and a smoother Anime tab.

### Changed

- Gruvbox is the default colour palette, and Retro is the default app icon. If you picked a palette or an icon, you keep it. Ember and Classic are still in Settings → Appearance.

### Fixed

- Switching between Anime and Manga animates like the Movies & TV switch: the toggle slides, the header fades, and the page no longer jumps back to the top.

## [0.6.0] - versionCode 12

Watchd goes social: follow people, see what they're watching, rate everything and talk about it, without leaving the app.

### Added

- Star ratings on movie, show and episode pages: five stars with halves, saved to Trakt. Tap your rating again to remove it. AniList scores use the same stars.
- Community, from your profile: find people (AniList search, or an exact Trakt username), post an AniList status, and a feed of the people you follow with likes and replies.
- Profiles for Trakt and AniList users: bio, stats, follow and unfollow, followers and following, their AniList activity and lists, and on Trakt what they're watching now, recent history, watchlist and lists.
- Trakt lists: open, create and delete yours, and add a title to a list from its page.
- AniList custom lists on your anime and manga: tick the lists an entry belongs to, or make a new one.
- Discussions: the Discuss button on an anime page opens AniList's forum threads in the app. Read comments and replies, like them, and comment or reply when signed in to AniList. Spoilers stay hidden until you tap Show spoiler.
- Watch history: every Trakt play grouped by day, filtered by movies or episodes, with a way to remove a single play.
- Calendar: the next two weeks of episodes for your Trakt shows and the anime on your AniList.
- Swipe a show in Up next to the left to hide it, with undo. It goes on Trakt's hidden list, so other Trakt apps agree.
- More stats from Trakt and AniList: your ratings chart, and AniList's own numbers for anime and manga, including genres, formats, release years, studios, and the voice actors and staff you watch most.
- Search finds titles in your library as you type, offline and instantly, by the start of any word ("spy fam" finds Spy x Family).

### Changed

- Stats and Calendar work with only AniList connected.

## [0.5.6] - versionCode 11

Make Watchd yours: colour palettes, nine new app icons, manga, and backups that run on their own.

### Added

- Manga in the Anime tab and search. It's off by default: turn it on in Settings → Display.
- New-episode alerts for anime you're watching or planning on AniList, at the minute the episode airs.
- Up next shows how many episodes are left for each show and how long they'll take, plus a total. Turn it off in Settings → Content.
- Automatic backups to a folder you choose: twice a day, daily or weekly. The last five are kept.
- Privacy settings: save or clear search history, hide Watchd from screenshots and recent apps, and clear cached data.
- Colour palettes in Settings → Appearance: Ember, Catppuccin, Dracula, Nord, Gruvbox, Tokyo Night, Rosé Pine, Everforest, Solarized, Festive and Mono, each in light and dark, as well as wallpaper colours.
- Ten app icons to choose from: Classic, Midnight, Paper, Glacier, Sunset, Holiday, Bold, Hairline, Neon and Retro.
- Shared images come with a link. Anyone who taps it opens the title in Watchd, or gets a page to download the app.
- Your AniList status on an anime page is a single dropdown.

### Changed

- Screen transitions respond faster, and the banner no longer flickers over the poster when a title opens.
- The Undo button on the "marked as watched" message is now an icon.
- The About page shows the app icon you picked, the same in light and dark mode.

### Fixed

- Share cards no longer cut off long titles or let the poster cover them, in both the story and square formats.

## [0.5.5] - versionCode 10

Fewer taps to get back to what you're watching.

### Added

- Tapping a show in Up next or Upcoming opens that episode, not the show page.
- Episode pages have a Next button for the following episode and a link back to the show.
- Show pages you've started have a Continue card with your next episode, and the Seasons row scrolls to your current season, marked "You're here".
- Browse all movies and shows has a search field. Filters still apply to the results.
- Genres in the browse filters can be excluded: tap once to include a genre, twice to exclude it (it's crossed out), and a third time to clear it.

### Changed

- Segmented tabs (Continue, Movies & TV, your AniList lists, share formats) show only an icon for the tabs you're not on, so they take less room.
- On show and movie pages, the watchlist and Mark all watched buttons are larger, so they don't look like the genre tags. The genre tags are smaller.
- The anime page buttons are now "Episodes" and "Discuss", so their labels stay on one line.

## [0.5.4] - versionCode 9

Back to the Material 3 Expressive look, with posters that carry you from screen to screen.

### Changed

- Restored the 0.5.0 look: wavy progress lines, the multi-tone palette, tonal check buttons, coloured stat tiles and the original tab headers. The 0.5.1 and 0.5.2 style changes are undone; their behaviour fixes (one toast at a time, the earlier-episodes question, the watchlist) stay.
- Posters now fly into the page they open, and back again, from everywhere: every Movies & TV and Anime rail, Top 10, the airing schedule, Continue (Up next, Upcoming and Watchlist), Profile rows and lists, your AniList lists, person pages, More like this and anime relations. When the same title sits in two rails, the one you tapped is the one that moves.
- The big banner at the top of Movies & TV and Anime grows into the header of the page it opens.

### Added

- Upcoming cards on Continue open their show.

## [0.5.3] - versionCode 8

### Added

- Marking an episode, a movie or a whole series watched also puts it on your Trakt watchlist. Trakt takes a title off the watchlist when you watch it, so Watchd adds it back after every watch. Turn it off in Settings → Content and spoilers.

### Changed

- Continue's "Planned" row is now called Watchlist, and skips shows that already have an Up next row.

## [0.5.2] - versionCode 7

A design pass guided by the taste-skill rules: one focal point per screen, no shouty labels, a quiet background.

### Changed

- Continue: the show you're most likely to watch next is a larger card with its poster light behind it and one clear Mark watched button. The rest of Up next stays compact.
- Tab headers put the big title first with a quiet line under it, instead of a small uppercase orange label above it. The same goes for Your lists and person pages.
- The background behind the main tabs is a single faint ember light instead of two coloured glows.
- AniList list progress uses the same slim straight bar as Up next.

## [0.5.1] - versionCode 6

Calmer colours and fewer interruptions.

### Added

- Marking episode 5 when 1 to 4 are unwatched now asks whether to mark the earlier ones too, or just this one.

### Changed

- Only one "marked as watched" message shows at a time. Marking 20 episodes no longer queues 20 messages; the newest replaces the last.
- One accent colour: the purple secondary colours are now a warm neutral and the pink tertiary a soft amber, so ember is the only highlight.
- Up next uses neutral check buttons and slim straight progress bars, and its section titles match the other tabs.
- Profile stat tiles: watch time is highlighted and the rest are neutral.

## [0.5.0] - versionCode 5

Material 3 Expressive, a better Profile and fixed stats.

### Added

- Mark a whole series watched from its page, with a confirm and a little burst when it lands.
- Profile: choose whether the header shows your Trakt or AniList picture, name and banner (tap the pencil, or Settings → Accounts). The other account is a small chip, and AniList banners and Trakt VIP covers now show.
- See all on the Profile Shows, Movies and Watchlist rows.
- Imports and exports show a progress card with each step and batch counts, and keep going if you leave the page.

### Changed

- Material 3 Expressive throughout: Material Symbols Rounded icons, buttons that morph when pressed, connected toggle groups, a nav bar whose pill grows to show its label, and shaped icon tiles in Settings.
- The back gesture follows your finger and the page flies off when you let go, with no fade or jump.
- Title pages: description, seasons, trailers, where to watch, ratings, cast, more like this, then comments.
- Genre pills and anime tags use icons that match their theme instead of emojis, and every tag has one.
- Snackbars such as "Marked as watched" are rounded cards with an icon, a morphing Undo button and a countdown.
- Share images draw star ratings with icons.

### Fixed

- Stats showing 0 after loading. Trakt only gives its own totals to VIP members (everyone else gets zeros), so Watchd now keeps the numbers worked out from your history.
- Profile stat tiles no longer cut off long watch times.

## [0.4.0] - versionCode 4

Trakt sign-in, smoother navigation and a tidier Settings.

### Fixed

- Trakt sign-in. Watchd now signs in through auth.trakt.tv, as Trakt requires for every app, and shows Trakt's own message if a sign-in is refused instead of failing quietly.
- Dark mode: text that sat outside a card or list could draw black on the dark background. Everything now uses the theme's text color.
- Going back from Stats or any other page. The tabs and the floating nav move as one page now, so the nav bar no longer pops in over a page that is leaving, and no page shows through another mid-slide.

### Changed

- New back animation in the Material 3 style: the page shrinks with rounded corners and slides away to reveal the one below, following the back gesture. Opening a page slides it in as a card.
- Settings is split into categories (Accounts, Appearance, Display and tabs, Content and spoilers, Sync and alerts, Your data, Privacy) on a new home page. Stats lives on Profile.
- The website moved to watchd.thecodingant.in.

## [0.3.0] - versionCode 3

People pages and AniList.

### Added

- Person pages. Tap a cast member on a movie or show to see their photo, birthday, birthplace, bio, Known for and a full filmography split into Movies, TV and Crew. Tap a character on an anime page to open their voice actor: voice roles with the character's face on each poster, and staff work.
- AniList sign-in (Settings → Account, or the AniList card on Profile).
- Your AniList card on anime pages: set the status, step progress up or down, and score out of 100.
- Your lists: your AniList anime and manga, by status, with a +1 button on everything you're watching or reading.
- Send anime progress to AniList: after each sync, episodes you watched on Trakt raise your AniList progress for anime Watchd can map. Progress never goes down, and completed or dropped titles are left alone. On by default; switch it off in Settings.

## [0.2.0] - versionCode 2

A new look, a much bigger Anime tab and a proper Movies & TV discover page.

### Added

- Anime home: Trending carousel, a Top 10 for today, this week or this month, Airing in the next 24 hours, Picked for you (from what you watched), This season, Next season, Upcoming, All-time popular, Top rated, Top movies and genre tiles.
- Anime browse with every AniList filter: sort, format, status, season, year, genres, minimum score, country and 18+. Filters wrap onto lines instead of scrolling sideways, and the ones you picked show as removable chips.
- A seven-day airing schedule with a day picker.
- Movies & TV home: trending this week, Top 10 today, Picked for you, Now playing, Upcoming, Airing today, On the air, Popular, Top rated and genre tiles. Browse with sort, genres, year, minimum rating, language and country filters.
- Search covers anime too, with scope and sort filters.
- Import from Bingers: the export ZIP brings watches (with rewatches), ratings, the watchlist and favourites into Trakt.
- Display settings: grid or list, grid columns, titles below, on or hidden from posters, ratings on posters, which tabs to show and the start tab.
- Continue watching filter: All, Movies & TV or Anime.
- Fun genre pills with emoji, and tag meters that fill to their rank. Tap a genre to browse it.
- A new About page with credits and a Ko-fi link.
- GitHub releases now include the Play bundle (.aab) as well as the APK.

### Changed

- A floating pill navigation bar, and the Profile tab replaces Settings.
- A darker, warmer theme with gradients, and editorial headers on every tab.
- Trailers come right after the overview. The separate Trailer button is gone.
- The Movies / TV switch is a small pill toggle.
- Smoother back navigation: pages no longer show through each other while sliding.
- Cards stay the same height when titles wrap.
- Sign-in errors show Trakt's own reason instead of only "HTTP 400".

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
