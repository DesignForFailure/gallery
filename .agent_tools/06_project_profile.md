<!-- SPDX-FileCopyrightText: 2026 DesignForFailure -->
<!-- SPDX-License-Identifier: AGPL-3.0-or-later -->
# 06 Project Profile

Every value specific to this repository lives here; the rule files `00` to `05` never restate them. Scripts read the `- Key: value` lines: put paths, commands and mode words in backticks, keep an optional hint in parentheses after the value, and write `none` where a field does not apply. Update this file when the stack, commands, structure or modes change.

## Governance
- Installed version: `1.1.0` (the skill version that installed these rules)

## License
- SPDX identifier: `AGPL-3.0-or-later` (SPDX id of the repository's license, or `none`)
- Copyright holder: `DesignForFailure` (name used in `SPDX-FileCopyrightText`, or `none`)
- License check command: `uvx reuse lint` (REUSE specification 3.3; `none` when the license is `none`)
- Versioning scheme: `Semantic Versioning` (as used in the changelog)

## Stack
- Languages: `Kotlin and Jetpack Compose (Android app in Android/src), plus Markdown and JavaScript skills` (languages and main frameworks)
- Quality checks: `uvx reuse lint`, `python3 scripts/check_upstream_licensing.py` (commands that must pass before a task is done, in order)
- Layers: `Android/src/app (the app), skills (agent skills), mcp (MCP sample), model_allowlists (model lists)` (each layer or boundary and what it owns)
- Invariants: `Never edit Google headers or other upstream notices; new files get SPDX tags (2026 DesignForFailure, AGPL-3.0-or-later); an edit to an upstream file adds a "Modified by DesignForFailure, <year>: ..." line below the Google header and is followed by `python3 scripts/check_upstream_licensing.py --fix` (it regenerates the modified-files block of REUSE.toml between its markers; never edit that block by hand); after merging from upstream set `commit` in UPSTREAM_BASELINE.toml first (README, "After merging from upstream"); never rely on the catch-all annotation for files you wrote` (contracts that must never break)

## Workflow
- Agents may commit: `no` (`yes` or `no`; the session-log mode `git` needs `yes`)
- Session log mode: `file` (`file`, `fragments`, `git` or `none`)
- Changelog file: `CHANGELOG.md` (path, or `none`)
- Changelog mode: `file` (`file` or `fragments`)
- Decision records: `none` (a folder such as `docs/decisions/`, or `none`)

## Tree
- Tree file: `none` (file holding the tree, or `none`)
- Tree heading: `Repository Tree` (heading of the section the tree lives in)
- Tree detail: `full` (`full`, `depth:N` or `directories`)
- Tree excludes: `none` (comma-separated paths to leave out)
