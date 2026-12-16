# Contributing to Watchd

Thanks for helping! Bug reports, feature ideas, translations and pull requests are all welcome.

## Before you start

- For anything bigger than a small fix, please open an issue first so we can agree on the approach.
- Be kind. This project follows the [Code of Conduct](CODE_OF_CONDUCT.md).

## Development setup

See [Building](README.md#building) in the README. You can work on most of the app without any API keys. AniList needs none, and the TMDB and Trakt screens tell you when a key is missing.

## Pull requests

1. Branch from `main`.
2. Keep changes focused. One feature or fix per PR.
3. Run the same checks CI runs:

   ```sh
   ./gradlew ktlintCheck detekt testDebugUnitTest assembleDebug
   ```

4. Add or update tests for logic changes (repositories, mappers, ViewModels and utilities).
5. For UI changes, include before and after screenshots in light and dark themes.
6. Put every user-facing string in `res/values/strings.xml`, never hard-coded.

## Code style

- Kotlin official style, enforced by ktlint (`./gradlew ktlintFormat` fixes most of it) and detekt with the Compose rules.
- Composables take a `modifier: Modifier = Modifier` parameter.
- Use skeleton loaders, not spinners.
- Add accessibility labels (`contentDescription`) for meaningful images and icons.

## Translations

Strings live in `app/src/main/res/values/strings.xml`. To add a language, create `values-<lang>/strings.xml` and add the locale to `res/xml/locales_config.xml`.
