<!-- SPDX-FileCopyrightText: 2026 DesignForFailure -->
<!-- SPDX-License-Identifier: AGPL-3.0-or-later -->
# 07 Project Memory

What an agent must know that the code does not say. Read in full at the start of a task.

## Rules
- At most 100 lines in this file, enforced by `check.py`. Short bullets, one fact each, present tense.
- Add a fact only if the next agent would otherwise get it wrong or waste time. Not a session story (that is the session log); not facts the profile or the code already state.
- When a fact stops being true, edit or remove it. Remove entries that are no longer needed to stay under the cap.

## Gotchas
- The app name, application id and source repository come from `Android/src/app/branding.properties`; the values are provisional (owner's decision). Never put Google's name back.
- Legal texts in the APK (`assets/legal/`) are copied from the repository root (`NOTICE`, `SOURCE_OFFER.txt`) and `LICENSES/*.txt` by the `generateLegalAssets` task; add a new license text there and to `LegalDocuments.kt`.
- The deep-link scheme is the application id in lower case (`BuildConfig.DEEP_LINK_SCHEME`, manifest placeholder `deepLinkScheme`), never Google's `com.google.ai.edge.gallery`; build links with `DeepLinkPolicy.linkTo(...)` and give internal intents `setPackage`.
- MIT/BSD/CC0 dependencies need their license text in `third_party_notices/` and a line in its `manifest.txt`; `generate<Variant>ThirdPartyNotices` in `app/build.gradle.kts` reads the packaged dependencies and fails the build when one is missing.
- A prompt from a deep link is shown whole and sent unchanged (`DeepLinkPrompt`); never show a cut-down copy of text the agent will receive.
- The skills exist twice: `skills/` (published to Pages) and `Android/src/app/src/main/assets/skills/` (packaged in the APK). Change both.

## Decisions in force

## Non-obvious facts
