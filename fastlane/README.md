# Play Store listing

This folder follows the [fastlane `supply`](https://docs.fastlane.tools/actions/supply/) layout, so the listing can be uploaded with `fastlane supply` or pasted into Play Console by hand.

| File | Limit |
| --- | --- |
| `en-US/title.txt` | 30 characters |
| `en-US/short_description.txt` | 80 characters |
| `en-US/full_description.txt` | 4000 characters |
| `en-US/changelogs/<versionCode>.txt` | 500 characters |
| `en-US/images/icon.png` | 512 × 512 PNG |
| `en-US/images/featureGraphic.png` | 1024 × 500 PNG |
| `en-US/images/phoneScreenshots/` | 2 to 8 PNG or JPEG, 16:9 or 9:16 |

The icon, feature graphic and phone screenshots are generated from the HTML in `store/`, in the default Gruvbox palette with the Retro icon, around app screens rendered by the screenshot tests.

**With real posters (normal path):** run the **Store graphics** workflow (Actions → Store graphics → Run workflow). It looks up the sample titles' TMDB poster paths with the `TMDB_READ_TOKEN` secret (`store/fetch_tmdb.py`), renders the screenshot tests with `-PscreenshotsFetch` so TMDB and AniList images are downloaded, crops the screens (`store/crop_screens.py`) and runs `node store/render.js`. The result is pushed to the `store-graphics` branch; check it, then fast-forward `main` to it.

**Locally:** without a TMDB token, posters that aren't cached draw as gradients.

```sh
./gradlew recordRoborazziDebug -Pscreenshots --tests "app.watchd.screenshots.*"
python3 store/crop_screens.py
node store/render.js
```

The profile header render is never used: its sample data has a real name in it. Captions live in `store/render.js`.

## Screenshots from a device

To replace the generated set with captures from a real device:

1. Install a release-like build with real keys (`./gradlew installRelease`, or a debug build with keys in `local.properties`).
2. Sign in to Trakt with an account that has some history, so Continue watching, Stats and Up next aren't empty.
3. Use a Pixel-sized device or emulator (1080 × 2400) in light theme with dynamic color off, and turn on demo mode to clean up the status bar:

   ```sh
   adb shell settings put global sysui_demo_allowed 1
   adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0900
   adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
   adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
   ```

4. Capture each screen with `adb exec-out screencap -p > fastlane/metadata/android/en-US/images/phoneScreenshots/01_continue.png`.

Suggested order: Continue watching, a title page, Anime seasonal, an anime page, Stats, a share image, widgets on the home screen, comments with spoiler blur.
