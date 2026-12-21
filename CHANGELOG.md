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
- Unit tests for zip extraction paths, skill file serving, deep link policy, backup rules, intent approval and the legal texts, and a test for the bundled skill pages.

### Changed

- The app no longer presents itself as Google's: name, icon, welcome text (no Google Terms of Service or Privacy Policy), README (no Google Play or App Store links) and the release check (this fork's repository).
- README describes the network use of the app instead of claiming it needs no internet; DEVELOPMENT.md lists the build prerequisites.
- `read_calendar_events` and `schedule_notification` ask the user before each call. A prompt that arrives through a deep link is shown for approval before the agent receives it.
- Android backup and device transfer are off; backup rules exclude everything.
- Workflows: pinned action versions, a read-only token, unit tests in the Android build. Gradle wrapper distribution checksum.
- Unused dependencies removed (play-services-tflite, security-crypto).
- The built-in skills load scripts with a pinned version and an integrity hash; the mood tracker inserts comments as text.
- roadmap.md no longer names the author's phone.

### Fixed

- Zip extraction rejects entries that would leave the target directory.
- Imported skills are served by the WebView from the skills directory only, not the whole app files directory.
- The `deeplink` intent extra no longer opens web links; tokens, secrets, tool input and result text, and intent extras are no longer written to logcat.
- The camera picture URI used a FileProvider authority that did not match the application id.
