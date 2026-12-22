<!-- SPDX-FileCopyrightText: 2026 DesignForFailure -->
<!-- SPDX-License-Identifier: AGPL-3.0-or-later -->
# Agent Session Log (Machine Readable)

> APPEND ONLY.
> Required entry format: `- [YYYY-MM-DD] {File Changed}: {Technical Summary}`
> Regex guide: `^- \[[0-9]{4}-[0-9]{2}-[0-9]{2}\] [^:]+: .+$`

## Rules
- One completed task = one entry. Do not edit, delete, or reorder existing entries.
- `File Changed` must name concrete file(s) or directory scope, and must not contain a colon.
- `Technical Summary` must be concise and technical (no narrative fluff). An entry is at most 200 characters.
- Read only the 20 newest entries, never the whole log.
- Where the entry goes depends on the profile's `Session log mode`:
  - `file`: append the line at the end of this file, below `## Entries`.
  - `fragments`: write the line as the only line of `.agent_tools/log/YYYY-MM-DD-slug.md` (slug: lowercase words joined by hyphens). Never edit an existing fragment. The skill's `release.py --archive-log` rolls old fragments into monthly archives.
  - `git`: no entry; the commit message is the record, so the profile must also allow agents to commit.
  - `none`: no entry.

## Entries
- [2026-12-21] REUSE.toml, SystemPromptHelperTest.kt, AGENTS.md, .agent_tools: narrowed license globs, plain AGPL header on fork-authored test, installed governance layer
- [2026-12-21] scripts/check_upstream_licensing.py, UPSTREAM_BASELINE.toml, REUSE.toml, reuse.yml, README.md: generated modified-files block from upstream baseline, added checker, tests, CI job, merge procedure
- [2026-12-21] Android/src/app, README.md, DEVELOPMENT.md, NOTICE, SOURCE_OFFER.txt, .github/workflows: publication-readiness fixes (legal screen and assets, branding properties, backup, zip slip, WebView file serving, deep link approval, intent approval, skill page integrity, workflow pinning, docs)
- [2026-12-21] Android/src/app (DeepLinkPrompt, AgentChatScreen, HuggingFaceHost, build.gradle.kts, manifest, strings), third_party_notices/, scripts/check_upstream_licensing.py, .gitignore files, SOURCE_OFFER.txt, CHANGELOG.md: review fixes (full deep-link approval with limit, third-party notices generated from the dependencies, Google artwork and wording removed, scheme from application id, dirty build commit, token host check, checker sees dot-files)
- [2026-12-22] REUSE.toml, LICENSES/LicenseRef-tinygarden-Unverified.txt, NOTICE, README.md, CHANGELOG.md, LegalDocuments.kt: labelled the Tiny Garden png, svg, mp3 and js assets as provenance not verified, same pattern as the 04b03 font
