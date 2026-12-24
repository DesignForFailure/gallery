<!-- SPDX-FileCopyrightText: 2026 DesignForFailure -->
<!-- SPDX-License-Identifier: AGPL-3.0-or-later -->
# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project follows Semantic Versioning.

## [Unreleased]

### Added

- A licensing checker (`scripts/check_upstream_licensing.py`, `UPSTREAM_BASELINE.toml`) that generates the modified-files list in `REUSE.toml` from a comparison with upstream and runs in CI.
- An "About and licenses" screen in Settings and the legal texts in the APK assets (`legal/`): AGPL and other license texts, NOTICE, a source offer (`SOURCE_OFFER.txt`) and the commit the build was made from. The third-party library list stays generated from the build's dependencies.
- `Android/src/app/branding.properties`: one place for the product name, application id and source repository (provisional values; the product name is the owner's decision). A neutral placeholder icon.
- Optional release signing from an untracked `keystore.properties`.
- Third-party notices in the APK: the copyright notices and license texts of the MIT, BSD and CC0 components (MCP Kotlin SDK, Checker Qual, autolink-java, reactive-streams, libyuv) and the notice file that the LiteRT-LM native libraries carry. The build generates them from the dependencies it packages (`third_party_notices/`, `GenerateThirdPartyNotices` in `Android/src/app/build.gradle.kts`) and fails when a text is missing or a packaged MIT/BSD/CC0 dependency has no entry.
- Unit tests for zip extraction paths, skill file serving, deep link policy, backup rules, intent approval and the legal texts, and a test for the bundled skill pages.

### Changed

- The Tiny Garden art and audio (`.png`, `.svg`, `.mp3` in `Android/src/app/src/main/assets/tinygarden/`) are labelled `LicenseRef-tinygarden-Unverified` in `REUSE.toml` instead of Apache-2.0. The game's own Credits panel names the graphics pack and the sound authors; upstream distributes the files in an Apache-2.0 repository; the terms under which upstream obtained them, and whether they allow redistribution by others, are not verified. The JavaScript bundle keeps Apache-2.0 (Google's header). `NOTICE`, `LICENSES/LicenseRef-tinygarden-Unverified.txt` and the "About and licenses" screen say so. No file was removed.
- The app no longer presents itself as Google's: name, icon, welcome text (no Google Terms of Service or Privacy Policy), README (no Google Play or App Store links) and the release check (this fork's repository).
- README describes the network use of the app instead of claiming it needs no internet; DEVELOPMENT.md lists the build prerequisites.
- `read_calendar_events` and `schedule_notification` ask the user before each call. A prompt that arrives through a deep link is shown in full (scrollable, with its length) and sent unchanged after approval; a prompt over 4000 characters is refused (`DeepLinkPrompt`), and the approval is tied to that exact prompt.
- A deep-link prompt may contain zero-width joiners and non-joiners, emoji variation selectors (only after a character that has a variation sequence in Unicode's table, and after a digit, `#` or `*` only as a keycap with U+20E3) and the England, Scotland and Wales flags where they join something (emoji sequences, Persian and other Arabic-script words, Indic conjuncts), within caps; elsewhere they are still refused. The dialog states how many joining characters the prompt holds. Rules and limits: `docs/DEEP_LINK_PROMPTS.md`.
- Deep-link prompts: a line counts as blank when it holds only white space of any kind (not only spaces and tabs, so lines of no-break or ideographic spaces can no longer push the text out of sight), runs of more than one non-ASCII space (except a two-space ideographic indent) or of more than 8 white-space characters inside a line become one space; a combining mark on white space and more than 8 stacked marks on one character are refused, and so is a long prompt that is more than a quarter unusual white space; a ZWNJ between two Arabic-script letters that changes nothing on screen (Persian kar-ZWNJ-ha, Urdu be-ZWNJ-shumar) and a zero-width space between letters of Khmer, Thai, Lao or Burmese are removed before the prompt is shown and sent (the dialog says how many), so they add no hidden capacity; the approval dialog has a footer that is never clipped (characters and line breaks plus one, a scroll note when the prompt does not fit its box, the buttons), a prompt box of at least three lines, and scrolls as a whole when the screen is too small for both; every Unicode check uses `android.icu`, the data the unit tests also use. Rules, limits and what can still be hidden: `docs/DEEP_LINK_PROMPTS.md`.
- `lintRelease` reports no errors: the eight upstream `NonObservableLocale` findings are fixed (locale read from the composition) and the Android workflow runs `lintRelease`.
- The app link scheme is the application id (`branding.properties`) instead of Google's `com.google.ai.edge.gallery`, and notification and download links are sent to this app only. Notifications scheduled with the old scheme are not followed.
- The two third-party disclaimers name the product instead of Google, and the MCP client name sent to MCP servers is the product name.
- The commit shown in "About and licenses" ends in `-dirty` when the build had uncommitted changes; `SOURCE_OFFER.txt` explains it.
- Android backup and device transfer are off; backup rules exclude everything.
- Workflows: pinned action versions, a read-only token, unit tests in the Android build. Gradle wrapper distribution checksum.
- Unused dependencies removed (play-services-tflite, security-crypto). Google's unused logo, icon and splash drawables removed from the APK.
- The built-in skills load scripts with a pinned version and an integrity hash; the mood tracker inserts comments as text.
- roadmap.md no longer names the author's phone.

### Fixed

- Zip extraction rejects entries that would leave the target directory.
- Imported skills are served by the WebView from the skills directory only, not the whole app files directory.
- The `deeplink` intent extra no longer opens web links; tokens, secrets, tool input and result text, and intent extras are no longer written to logcat.
- The Hugging Face access token is sent only to `https://huggingface.co` (exact host), not to every URL that starts with that text.
- `scripts/check_upstream_licensing.py` now checks `.gitignore` and similar dot-files for the "Modified by" line; the two modified `.gitignore` files carry it.
- The `ZipPaths` documentation and test name now say that absolute entry names are resolved inside the target directory.
- The camera picture URI used a FileProvider authority that did not match the application id.
