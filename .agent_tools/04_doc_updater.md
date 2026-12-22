<!-- SPDX-FileCopyrightText: 2026 DesignForFailure -->
<!-- SPDX-License-Identifier: AGPL-3.0-or-later -->
# 04 Documentation Updater (Strict)

## README Update Rules
When structure or workflows change, update the README in the same task:
- Setup and run commands must be executable as documented.
- Architecture and security notes must reflect current behavior.

## Changelog Update Rules
The profile's `Changelog file` and `Changelog mode` decide how (`none` means no changelog):
- `file`: add bullets under `### Added`, `### Changed` or `### Fixed` below `## [Unreleased]`. Read only that section, never the whole file.
- `fragments`: add one file `changelog.d/<type>-<slug>.md` per change, with one or more bullets. `<type>` is one of `added`, `changed`, `deprecated`, `removed`, `fixed`, `security`; `<slug>` is lowercase words joined by hyphens. Releases are cut with the skill's `release.py`.
- Include the impacted component or file where useful.

## Decision Records
If the profile's `Decision records` is a folder, record each architecture decision there as `NNNN-slug.md` (four digits, lowercase slug).

## Consistency Rule
Documentation and code must not drift; update docs in the same change whenever feasible.

## Repository Tree Mapping
- The profile's `Tree file`, `Tree heading`, `Tree detail` and `Tree excludes` define the tree. If `Tree file` is `none`, there is no tree to maintain.
- The tree is a section of the tree file: the heading, then one fenced `text` block. Replace only that section.
- Detail `full` lists every file, `depth:N` lists directories down to level N with file counts below, `directories` lists directories only with file counts.
- Files come from `git ls-files --cached --others --exclude-standard`, minus `Tree excludes`; the tree file itself is included.
- If files or directories are added, moved, renamed, or deleted, rebuild the tree in the same task with `tree.py <repo> --write` from the skill. Without the skill, build it by hand so that it matches `tree.py`'s output exactly.
