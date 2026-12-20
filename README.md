<div align="center">
  <img src="branding/orbix-icon-512.png" width="132" height="132" alt="Orbix icon" />

  <h1>Orbix</h1>
  <p><strong>Everything you follow, in calm orbit.</strong></p>
  <p>An editorial Android RSS reader built with Jetpack Compose and Material 3 Expressive.</p>

  <p>
    <a href="https://github.com/SriviharReddy/orbix-rss/releases/latest">
      <img alt="Latest Release" src="https://img.shields.io/github/v/release/SriviharReddy/orbix-rss?color=72D6DF&labelColor=171E20&style=flat-square" />
    </a>
    <a href="https://github.com/SriviharReddy/orbix-rss/actions/workflows/build_commit.yaml">
      <img alt="Build Status" src="https://img.shields.io/github/actions/workflow/status/SriviharReddy/orbix-rss/build_commit.yaml?branch=main&label=build&color=C6DC7E&labelColor=171E20&style=flat-square" />
    </a>
    <a href="LICENSE">
      <img alt="License" src="https://img.shields.io/github/license/SriviharReddy/orbix-rss?color=72D6DF&labelColor=171E20&style=flat-square" />
    </a>
    <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-C6DC7E?labelColor=171E20&style=flat-square" />
  </p>

  <p>
    <a href="#features">Features</a> &middot;
    <a href="#screenshots">Screenshots</a> &middot;
    <a href="#supported-accounts">Accounts</a> &middot;
    <a href="#download">Download</a> &middot;
    <a href="#build-from-source">Build</a> &middot;
    <a href="#branding">Branding</a>
  </p>
</div>

<br />

## Screenshots

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/flow.png" width="19%" alt="Editorial article flow" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/feeds.png" width="19%" alt="Navigation drawer and feed groups" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/read.png" width="19%" alt="Article reading view" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/browser.png" width="19%" alt="Embedded WebView browser" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/settings.png" width="19%" alt="Settings screen" />
</p>

<p align="center">
  <sub><i>Article Flow &nbsp;&bull;&nbsp; Feed Drawer &nbsp;&bull;&nbsp; Reading View &nbsp;&bull;&nbsp; Embedded WebView &nbsp;&bull;&nbsp; Settings</i></sub>
</p>

---

## Features

**Orbix** is a chronological, ad-free, privacy-first RSS reader forked from [ReadYou](https://github.com/ReadYouApp/ReadYou) with a custom editorial design system.

- **Editorial Magazine Flow** — Balanced mix of 2-column cards, compact rows, and full-width hero stories with category filter pills, unread/starred filtering, search, and adaptive two-pane tablet layouts.
- **Distraction-Free Reading** — Clean typography pairing **Roboto Slab** headlines with **Google Sans Flex** body copy, readability optimization, and full-content extraction via Readability4J.
- **Long-Press Embedded WebView** — Long-press any article card to open it in a clean custom embedded WebView with floating dark-glass chrome, one-tap Reader Mode switching, a collapsible article card (Save, Mark Read/Unread, Share), a per-site ad & tracker blocking shield with live blocked-request count, and document-start paywall filter scriptlets.
- **Read Aloud (TTS)** — Listen to articles directly from the reading screen with playback controls.
- **Home Screen Widgets** — Glance-based article list and article card widgets with configurable sources.
- **Private & Local-First** — No tracking or analytics; account credentials and feeds stay in the local database on your device.
- **OPML & Background Sync** — Import/export OPML subscriptions, auto-discover RSS links, receive new article notifications, and check for updates directly from GitHub Releases.

---

## Supported Accounts

Use Orbix completely offline with local feeds, or connect an existing sync service:

| Service | Status |
| --- | --- |
| Local (RSS / Atom / JSON) | Supported |
| Feedly (Cloud API v3) | Supported |
| FreshRSS | Supported |
| Google Reader API | Supported |
| Fever API | Supported |
| Inoreader | Supported |

---

## Download

- **Releases:** Grab the latest APK from [GitHub Releases](https://github.com/SriviharReddy/orbix-rss/releases/latest).
- **CI Builds:** Download the latest version-bump build artifact from [GitHub Actions](https://github.com/SriviharReddy/orbix-rss/actions/workflows/build_commit.yaml) (GitHub login required).

Orbix uses application ID `io.github.sriviharreddy.orbix`, so it can be installed side by side with upstream ReadYou without conflicts.

> **Note:** Until a persistent release keystore is configured in repository secrets, CI release builds fall back to an ephemeral debug signature. Installing a newer release over an earlier debug-signed build may require uninstalling the previous version first.

---

## Build from Source

**Requirements:** Android Studio (latest), JDK 17, Android SDK 36 (minimum target Android 8.0 / API 26).

```bash
git clone https://github.com/SriviharReddy/orbix-rss.git
cd orbix-rss
```

- **Debug APK (local):**
  ```bash
  ./gradlew assembleGithubDebug
  ```
- **Release APK (local):**
  ```bash
  ./gradlew assembleGithubRelease
  ```
- **Unit tests:**
  ```bash
  ./gradlew testGithubReleaseUnitTest
  ```

### Release Signing (CI & Local)

Automated releases run via [`.github/workflows/release.yml`](.github/workflows/release.yml) whenever a `v*` tag is pushed. To sign builds with your own key:

- **In GitHub Actions:** Set repository secrets `ORBIX_KEYSTORE_BASE64`, `ORBIX_KEYSTORE_PASSWORD`, `ORBIX_KEY_ALIAS`, and `ORBIX_KEY_PASSWORD`.
- **Locally:** Provide the `ORBIX_KEYSTORE_*` environment variables (with `ORBIX_KEYSTORE_PATH` pointing to your `.jks`) or create `signature/keystore_release.properties` (gitignored).

Without these configured, debug and release builds fall back to the default Android debug keystore so they remain installable for testing.

---

## Branding

Orbix uses the **Aperture Orbit** mark and a dark teal / sage-lime editorial palette (`#0D1213` canvas, `#72D6DF` accent, `#C6DC7E` pulse). Full geometry, color tokens, typography rules, and vector assets live in [`branding/BRAND.md`](branding/BRAND.md).

<p align="center">
  <img src="branding/orbix-brand-kit.png" width="85%" alt="Orbix Brand Identity System" />
</p>

---

## Credits

Orbix is built on top of [ReadYou](https://github.com/ReadYouApp/ReadYou) and the open-source libraries that power it:

- [ReadYou](https://github.com/ReadYouApp/ReadYou) — Upstream foundation (GNU GPL v3.0)
- [Readability4J](https://github.com/dankito/Readability4J) — Full-article extraction
- [Rome](https://github.com/rometools/rome) — RSS/Atom feed parsing
- [opml-parser](https://github.com/mdewilde/opml-parser) — OPML import/export
- [compose-html](https://github.com/ireward/compose-html) — HTML rendering in Compose
- [AboutLibraries](https://github.com/mikepenz/AboutLibraries) — Open-source license attribution
- [MusicYou](https://github.com/Kyant0/MusicYou) — Monet color engine inspiration

---

## License

Released under the [GNU General Public License v3.0](LICENSE). Based on [ReadYou](https://github.com/ReadYouApp/ReadYou).
