# LinkPilot for Android

Choose the browser every time you open a link — the ones you used recently come first.

<p align="center"><img src="docs/screenshot.png" alt="LinkPilot" width="320"></p>

## Features

- Every link from another app opens a small sheet with your browsers; tap one to open the link there.
- The browser you used last is highlighted at the top, then the rest in recent-use order.
- Copy or share the link straight from the sheet; also works from the share menu ("Open link with…").
- Hide browsers you never use.
- Follows your wallpaper colours (Android 12+) and light/dark theme.
- No libraries, no internet permission — tiny and instant.

## Download

Get the latest APK from **[Releases](https://github.com/mostakim99m/LinkPilot-Android/releases/latest)** (`LinkPilot-x.y.z.apk`).

Requires Android 8.0 or newer.

## Getting started

1. Install the APK and open LinkPilot.
2. Tap **Set as default** and choose LinkPilot as the browser.
3. Tap any link in another app — pick the browser.

Apps that open links inside themselves (in-app browsers or Custom Tabs) do not send them to the default browser, so those links skip LinkPilot.

## Building

Every push to `main` builds a signed APK and publishes a release (version from `versionName` in `app/build.gradle.kts`). The signing key comes from the repository secrets `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`.

You can also upload a `.zip` of the updated project to the repo root (**Add file › Upload files**): it is unpacked into the repo, built and released automatically.

---

Developed by **Mostakim Alam**
