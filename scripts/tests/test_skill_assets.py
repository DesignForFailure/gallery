# SPDX-FileCopyrightText: 2026 DesignForFailure
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Checks on the HTML pages of the bundled skills (they run in a WebView with network access)."""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SKILL_PAGES = [
    p
    for base in (ROOT / "skills", ROOT / "Android/src/app/src/main/assets/skills")
    for p in base.rglob("*.html")
    # The piano and tiny garden bundles are third-party or minified assets, checked by REUSE instead.
    if "virtual-piano/assets" not in p.as_posix()
]


class SkillPageTests(unittest.TestCase):
    def test_pages_found(self):
        self.assertGreater(len(SKILL_PAGES), 3)

    def test_external_scripts_have_integrity(self):
        # Font stylesheets cannot be pinned (Google Fonts serves a different CSS per browser).
        tag = re.compile(r"<script\b[^>]*?src=\"(https?://[^\"]+)\"[^>]*>", re.S)
        for page in SKILL_PAGES:
            for m in tag.finditer(page.read_text(encoding="utf-8")):
                self.assertIn("integrity=", m.group(0), f"{page}: {m.group(1)} has no integrity attribute")

    def test_external_urls_are_pinned_to_a_version(self):
        for page in SKILL_PAGES:
            for url in re.findall(r"<script[^>]*src=\"(https?://[^\"]+)\"", page.read_text(encoding="utf-8")):
                self.assertRegex(url, r"@\d+\.\d+\.\d+|/\d+\.\d+\.\d+/", f"{page}: {url} is not version-pinned")

    def test_model_supplied_values_are_not_put_into_markup(self):
        for page in SKILL_PAGES:
            text = page.read_text(encoding="utf-8")
            for m in re.finditer(r"innerHTML\s*=\s*`([^`]*)`", text):
                self.assertNotIn("${", m.group(1), f"{page}: template with substitutions assigned to innerHTML")


if __name__ == "__main__":
    unittest.main()
