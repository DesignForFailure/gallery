<!-- SPDX-FileCopyrightText: 2026 DesignForFailure -->
<!-- SPDX-License-Identifier: AGPL-3.0-or-later -->
# 01 Style Guide (Strict)

## Mandatory Header Pattern
Applies when the profile's `SPDX identifier` is not `none`. Every file the repository's owner wrote states its copyright and license in its first lines, as two SPDX tags in the file's own comment syntax:

<!-- REUSE-IgnoreStart -->
- `SPDX-FileCopyrightText: <year first committed> <holder>` (the holder is the profile's `Copyright holder`)
- `SPDX-License-Identifier: <the profile's SPDX identifier>`
<!-- REUSE-IgnoreEnd -->

Top-of-file order:
1. Lines that must stay first: shebang, encoding line, XML declaration, DOCTYPE.
2. The two SPDX tags. In YAML or Astro front matter they go inside it, directly after the opening fence.
3. Module docstring or file-purpose comment.
4. Imports grouped as stdlib, third-party, local.

Example (Python):
<!-- REUSE-IgnoreStart -->
```python
#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 Example Holder
# SPDX-License-Identifier: <the profile's SPDX identifier>
"""Module purpose and boundaries."""

from __future__ import annotations
```
<!-- REUSE-IgnoreEnd -->

Files that cannot hold a comment (JSON, binaries, lockfiles, fixtures compared byte for byte) and all third-party material are declared in `REUSE.toml` at the repository root and are never edited. License texts live in `LICENSES/`. Third-party notices are never removed or reworded.

The license check is the profile's `License check command` (`reuse lint`, REUSE specification 3.3). A new file without tags or a `REUSE.toml` entry fails it. The skill's `scripts/headers.py` inserts the tags in bulk.

## Import Rules
- Prefer abstract types from `collections.abc` over `typing` aliases when applicable (Python).
- Keep imports explicit, minimal, and sorted.
- Never wrap imports in `try`/`except` blocks.

## Comment Rules
- Comments must explain **why** a choice exists, not restate **what** code already expresses.
- Remove or update stale comments in the same change where code behavior changes.
- Avoid placeholder comments (`TODO` without owner/date/context).
