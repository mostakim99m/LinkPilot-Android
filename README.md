# LinkPilot for Android

Choose the browser every time you open a link — the ones you used recently come first.

<p align="center"><img src="docs/screenshot.png" alt="LinkPilot" width="560"></p>

## Features

- Every link from another app opens a small sheet with your browsers; tap one to open the link there.
- The browser you used last is highlighted at the top, then the rest in recent-use order.
- Apps that can open the link (YouTube, Maps, Play Store...) are listed next to the browsers.
- Tracking parameters (`utm_*`, `fbclid`, `gclid`...) are removed before the link opens.
- Hold a browser for more: **Always use for this site**, **Open in private tab** (Firefox and Firefox-based browsers), **Hide**.
- Optional **Always open in one browser** (off by default) — links skip the sheet; site rules still apply.
- Copy or share the link straight from the sheet; also works from the share menu ("Open link with…").
- Optional **grid layout**: browsers as icons, four in a row in the sheet and three on the main screen.
- Options and site rules live under the ⚙ icon on the main screen.
- Follows your wallpaper colours (Android 12+) and light/dark theme.
- No libraries, no internet permission — tiny and instant.

## Install

1. Download the latest `LinkPilot-x.y.z.apk` from **[Releases](https://github.com/mostakim99m/LinkPilot-Android/releases/latest)**.
2. Open it on your phone and allow *Install unknown apps* when asked. New versions install over the old one.

Requires Android 8.0 or newer.

## Getting started

1. Open LinkPilot and tap **Set as default**, then choose LinkPilot as the browser.
2. Tap a link in any app and pick the browser.

Apps that open links inside themselves (in-app browsers or Custom Tabs) do not send them to the default browser, so those links skip LinkPilot.

## Building

Every push to `main` builds the signed APK with GitHub Actions and publishes it under Releases (the last 5 are kept). To build manually: **Actions › Build APK › Run workflow**. Bump `versionName` in `app/build.gradle.kts` for a new version.

The signing key comes from the repository secrets `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`.

You can also upload a `.zip` of the updated project to the repo root (**Add file › Upload files**): it is unpacked into the repo, built and released automatically.

---

Developed by **Mostakim Alam**
