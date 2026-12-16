# Security policy

## Reporting a vulnerability

Please **do not open a public issue** for security problems.

Report vulnerabilities privately through GitHub's
[private vulnerability reporting](https://github.com/Nitesh000/watchd/security/advisories/new).
Include steps to reproduce, the app version, and the impact you expect.

You should get a reply within 7 days. Once a fix ships, we'll credit you in the release notes unless you'd rather stay anonymous.

## Scope

Watchd has no backend. It talks directly to Trakt, TMDB and AniList. In scope:

- The Android app: token storage, deep links, intents, WebView or custom-tab handling, and exported components.
- The website hosted on GitHub Pages.

Out of scope: vulnerabilities in Trakt, TMDB, AniList or JustWatch. Please report those to the services themselves.

## Known limitation

Trakt's OAuth flow needs a client secret, which ships inside the APK, as it does in most open-source Trakt clients. Treat it as public. It can't be used to read anyone's data without their own sign-in.
