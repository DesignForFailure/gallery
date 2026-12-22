# SPDX-FileCopyrightText: 2026 DesignForFailure
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Tests for scripts/check_upstream_licensing.py, on throwaway git repositories.

Run: python3 -m unittest discover -s scripts/tests -p 'test_check_upstream_licensing.py'
The same file is kept in the Feather-Quill and gallery repositories.
"""

import contextlib
import io
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import check_upstream_licensing as chk  # noqa: E402

COPY = "SPDX-" + "FileCopyrightText"
LIC = "SPDX-" + "License-Identifier"
OWNER_HEADER = f"// {COPY}: 2026 Owner\n// {LIC}: AGPL-3.0-or-later\n"
# The next line is a made-up upstream notice; keep it out of what REUSE reads as a holder.
# REUSE-IgnoreStart
UP_HEADER = "// Copyright Upstream Inc. Licensed under the Apache License 2.0.\n"
# REUSE-IgnoreEnd
NOTICE = "// Modified by Owner, 2026: changed things.\n"

ENV = {
    **os.environ,
    "GIT_CONFIG_GLOBAL": os.devnull,
    "GIT_CONFIG_SYSTEM": os.devnull,
    "GIT_AUTHOR_NAME": "t", "GIT_AUTHOR_EMAIL": "t@example.invalid",
    "GIT_COMMITTER_NAME": "t", "GIT_COMMITTER_EMAIL": "t@example.invalid",
}  # fmt: skip

REUSE_TOML = f"""# {COPY}: 2026 Owner
# {LIC}: AGPL-3.0-or-later

version = 1

[[annotations]]
path = "**"
precedence = "closest"
{COPY} = "Upstream Inc."
{LIC} = "Apache-2.0"

# hand-written block, must survive --fix untouched
[[annotations]]
path = ["data/*.bin", "NOTICE"]
precedence = "closest"
{COPY} = "2026 Owner"
{LIC} = "AGPL-3.0-or-later"

{chk.BEGIN_MARKER}
{chk.END_MARKER}

# trailing comment, also hand-written
"""


def git(root, *args):
    subprocess.run(["git", "-C", str(root), *args], check=True, capture_output=True, env=ENV)


def write(root, rel, content):
    p = Path(root) / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    if isinstance(content, bytes):
        p.write_bytes(content)
    else:
        p.write_text(content, encoding="utf-8")


def run(root, *args):
    out, err = io.StringIO(), io.StringIO()
    old = os.environ.copy()
    os.environ.update({k: v for k, v in ENV.items() if k.startswith("GIT_")})
    try:
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = chk.main(["--root", str(root), *args])
    finally:
        os.environ.clear()
        os.environ.update(old)
    return code, out.getvalue(), err.getvalue()


class Fixture(unittest.TestCase):
    """upstream repo -> baseline commit -> fork clone with a clean, correct state."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        base = Path(self.tmp.name)
        up = base / "upstream"
        up.mkdir()
        git(up, "init", "-q", "-b", "main")
        write(up, "src/a.kt", UP_HEADER + "class A\n")
        write(up, "src/b.kt", UP_HEADER + "class B\n")
        write(up, "src/c.kt", UP_HEADER + "class C\n")
        write(up, "config.json", '{"a": 1}\n')
        write(up, ".gitignore", "build\n")
        write(up, "LICENSE", "Apache text\n")
        write(up, "docs/guide.md", "# Guide\n" + "line\n" * 30)
        git(up, "add", "-A")
        git(up, "commit", "-q", "-m", "upstream")
        sha = subprocess.run(["git", "-C", str(up), "rev-parse", "HEAD"], capture_output=True, text=True, env=ENV).stdout.strip()
        self.sha = sha
        self.root = base / "fork"
        subprocess.run(["git", "clone", "-q", str(up), str(self.root)], check=True, env=ENV)
        write(self.root, "UPSTREAM_BASELINE.toml", self.baseline())
        write(self.root, "REUSE.toml", REUSE_TOML)
        write(self.root, "LICENSE", "AGPL text\n")  # modified, but a license text: skipped
        write(self.root, "src/own.kt", OWNER_HEADER + "class Own\n")
        write(self.root, "data/blob.bin", b"\0\1\2")  # owner-added, annotated in REUSE.toml
        write(self.root, "NOTICE", "notice\n")  # owner-added, annotated
        # src/a.kt: modified with a notice
        write(self.root, "src/a.kt", UP_HEADER + NOTICE + "class A2\n")
        self.commit("fork")
        code, out, err = run(self.root, "--fix")
        self.assertEqual(code, 0, out + err)
        self.commit("fix")

    def baseline(self, notice="required", exempt=""):
        return (
            f"# {COPY}: 2026 Owner\n# {LIC}: AGPL-3.0-or-later\n\n"
            f'repository = "https://example.invalid/up"\ncommit = "{self.sha}"\n'
            'upstream_license = "Apache-2.0"\nowner_license = "AGPL-3.0-or-later"\nowner_name = "Owner"\n'
            f'modified_copyright = ["Upstream Inc.", "2026 Owner"]\nmodified_notice = "{notice}"\nexempt = [{exempt}]\n'
        )

    def commit(self, msg="change"):
        git(self.root, "add", "-A")
        git(self.root, "commit", "-q", "--allow-empty", "-m", msg)

    def check(self, *args):
        return run(self.root, *args)

    def reuse_text(self):
        return (self.root / "REUSE.toml").read_text()


class CleanState(Fixture):
    def test_clean_passes_and_classifies(self):
        code, out, _ = self.check()
        self.assertEqual(code, 0, out)
        self.assertIn("1 modified", out)
        _, listing, _ = self.check("--list")
        self.assertIn("modified   src/a.kt", listing)
        self.assertIn("unchanged  src/b.kt", listing)
        self.assertIn("added      src/own.kt", listing)
        self.assertIn("exempt     LICENSE", listing)

    def test_chmod_only_is_unchanged(self):
        git(self.root, "update-index", "--chmod=+x", "src/b.kt")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 0, out)


class ModifiedFiles(Fixture):
    def test_modified_file_not_listed(self):
        write(self.root, "src/b.kt", UP_HEADER + NOTICE + "class B2\n")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[MODIFIED-NOT-LISTED] src/b.kt", out)
        self.assertIn("labelled Apache-2.0", out)

    def test_block_with_wrong_expression(self):
        t = self.reuse_text().replace(f'{LIC} = "Apache-2.0 AND AGPL-3.0-or-later"', f'{LIC} = "AGPL-3.0-or-later"')
        write(self.root, "REUSE.toml", t)
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[BLOCK-EXPRESSION]", out)
        self.assertIn("'Apache-2.0 AND AGPL-3.0-or-later'", out)

    def test_block_missing_holder(self):
        t = self.reuse_text().replace('"2026 Owner"]', "]", 1) if '"Upstream Inc.", "2026 Owner"]' not in self.reuse_text() else self.reuse_text().replace(', "2026 Owner"]', "]")
        write(self.root, "REUSE.toml", t)
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[BLOCK-HOLDER]", out)

    def test_later_annotation_overrides_combined(self):
        write(self.root, "REUSE.toml", self.reuse_text() + f'\n[[annotations]]\npath = "src/a.kt"\nprecedence = "override"\n{COPY} = "x"\n{LIC} = "Apache-2.0"\n')
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[MODIFIED-OVERRIDDEN] src/a.kt", out)

    def test_listed_but_identical_to_upstream(self):
        write(self.root, "src/a.kt", (Path(self.root) / "src/a.kt").read_text())  # keep
        git(self.root, "checkout", self.sha, "--", "src/a.kt")  # back to upstream content
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[LISTED-UNCHANGED] src/a.kt", out)
        self.assertIn("identical to upstream", out)

    def test_listed_but_deleted(self):
        git(self.root, "rm", "-q", "src/a.kt")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[LISTED-MISSING] src/a.kt", out)
        self.assertIn("no longer exists", out)

    def test_listed_but_owner_added(self):
        t = self.reuse_text().replace('  "src/a.kt",\n', '  "src/a.kt",\n  "src/own.kt",\n')
        write(self.root, "REUSE.toml", t)
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[LISTED-ADDED] src/own.kt", out)

    def test_modified_notice_required_for_commentable_only(self):
        write(self.root, "src/b.kt", UP_HEADER + "class B2\n")  # commentable, no notice
        write(self.root, "config.json", '{"a": 2}\n')  # not commentable
        self.commit()
        self.check("--fix")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[MODIFIED-NO-NOTICE] src/b.kt", out)
        self.assertNotIn("config.json:", out)

    def test_modified_gitignore_needs_a_notice(self):
        # Dot-files without an extension take "#" comments, so they need the notice too.
        write(self.root, ".gitignore", "build\n*.keystore\n")
        self.commit()
        self.check("--fix")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[MODIFIED-NO-NOTICE] .gitignore", out)
        write(self.root, ".gitignore", "# Modified by Owner, 2026: ignore keys.\nbuild\n*.keystore\n")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 0, out)

    def test_modified_notice_can_be_switched_off(self):
        write(self.root, "UPSTREAM_BASELINE.toml", self.baseline(notice="off"))
        write(self.root, "src/b.kt", UP_HEADER + "class B2\n")
        self.commit()
        self.check("--fix")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 0, out)

    def test_in_file_license_tag_must_fit_combined(self):
        write(self.root, "src/a.kt", f"// {LIC}: GPL-2.0-only\n" + NOTICE + "class A2\n")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[MODIFIED-HEADER] src/a.kt", out)

    def test_exempt_modified_file_is_not_listed(self):
        write(self.root, "UPSTREAM_BASELINE.toml", self.baseline(exempt='"docs/*.md"'))
        write(self.root, "docs/guide.md", "# Other\n")
        self.commit()
        code, out, _ = self.check("--fix")
        self.assertEqual(code, 0, out)
        self.assertNotIn('"docs/guide.md"', self.reuse_text())


class OwnerAdded(Fixture):
    def test_added_without_header(self):
        write(self.root, "src/new.kt", "class New\n")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[OWNER-ADDED-NO-LICENSE] src/new.kt", out)

    def test_added_with_wrong_license_header(self):
        write(self.root, "src/new.kt", f"// {COPY}: 2026 Owner\n// {LIC}: MIT\nclass New\n")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[OWNER-ADDED-NO-LICENSE] src/new.kt", out)

    def test_added_with_other_holder(self):
        write(self.root, "src/new.kt", f"// {COPY}: 2026 Someone Else\n// {LIC}: AGPL-3.0-or-later\n")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("src/new.kt", out)

    def test_added_with_header_passes_and_annotation_passes(self):
        write(self.root, "src/new.kt", OWNER_HEADER + "class New\n")
        write(self.root, "data/more.bin", b"\0")  # matches the hand-written data/*.bin block
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 0, out)

    def test_header_quoted_in_prose_is_ignored(self):
        write(self.root, "doc.md", f"# Title\n\nUse `{LIC}: MIT` somewhere.\n")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[OWNER-ADDED-NO-LICENSE] doc.md", out)

    def test_unchanged_file_claimed_by_owner(self):
        write(self.root, "REUSE.toml", self.reuse_text() + f'\n[[annotations]]\npath = "src/c.kt"\nprecedence = "closest"\n{COPY} = "2026 Owner"\n{LIC} = "AGPL-3.0-or-later"\n')
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[UNCHANGED-CLAIMED] src/c.kt", out)


class RenamesAndDeletions(Fixture):
    def test_exact_rename_is_unchanged(self):
        (self.root / "src/moved").mkdir()
        git(self.root, "mv", "src/c.kt", "src/moved/c.kt")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 0, out)
        _, listing, _ = self.check("--list")
        self.assertIn("unchanged  src/moved/c.kt (from src/c.kt)", listing)

    def test_rename_with_edits_is_modified(self):
        git(self.root, "mv", "docs/guide.md", "docs/manual.md")
        write(self.root, "docs/manual.md", "# Guide\n" + "line\n" * 30 + "extra\n")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[MODIFIED-NOT-LISTED] docs/manual.md", out)
        self.assertIn("renamed from docs/guide.md", out)
        code, out, _ = self.check("--fix")  # lists it; the missing notice is still reported
        self.assertIn('"docs/manual.md"', self.reuse_text())
        self.assertNotIn("MODIFIED-NOT-LISTED", out)

    def test_deletion_is_reported_not_failed(self):
        git(self.root, "rm", "-q", "src/c.kt")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 0, out)
        self.assertIn("1 upstream files deleted", out)
        _, listing, _ = self.check("--list")
        self.assertIn("deleted    src/c.kt", listing)


class FixMode(Fixture):
    def test_fix_touches_only_the_generated_block(self):
        write(self.root, "src/b.kt", UP_HEADER + NOTICE + "class B2\n")
        self.commit()
        before = self.reuse_text()
        code, out, _ = self.check("--fix")
        self.assertEqual(code, 0, out)
        after = self.reuse_text()
        b0, e0 = before.index(chk.BEGIN_MARKER), before.index(chk.END_MARKER)
        b1, e1 = after.index(chk.BEGIN_MARKER), after.index(chk.END_MARKER)
        self.assertEqual(before[:b0], after[:b1])
        self.assertEqual(before[e0:], after[e1:])
        self.assertIn('"src/b.kt"', after)
        self.assertIn("hand-written block, must survive", after)

    def test_fix_is_idempotent_and_removes_stale_entries(self):
        git(self.root, "checkout", self.sha, "--", "src/a.kt")
        self.commit()
        self.assertEqual(self.check("--fix")[0], 0)
        once = self.reuse_text()
        self.assertNotIn('"src/a.kt"', once)
        out = self.check("--fix")[1]
        self.assertIn("already up to date", out)
        self.assertEqual(once, self.reuse_text())

    def test_fix_cannot_repair_owner_added_files(self):
        write(self.root, "src/new.kt", "class New\n")
        self.commit()
        code, out, _ = self.check("--fix")
        self.assertEqual(code, 1)
        self.assertIn("[OWNER-ADDED-NO-LICENSE] src/new.kt", out)

    def test_fix_appends_block_when_markers_are_missing(self):
        write(self.root, "REUSE.toml", REUSE_TOML.replace(chk.BEGIN_MARKER + "\n", "").replace(chk.END_MARKER + "\n", ""))
        self.commit()
        self.assertEqual(self.check()[0], 1)
        self.assertIn("[BLOCK-MISSING]", self.check()[1])
        self.assertEqual(self.check("--fix")[0], 0)
        self.assertIn(chk.BEGIN_MARKER, self.reuse_text())


class RunErrors(Fixture):
    def test_missing_baseline_commit(self):
        write(self.root, "UPSTREAM_BASELINE.toml", self.baseline().replace(self.sha, "1" * 40))
        code, _, err = self.check()
        self.assertEqual(code, 2)
        self.assertIn("is not in this clone", err)

    def test_bad_commit_value(self):
        write(self.root, "UPSTREAM_BASELINE.toml", self.baseline().replace(self.sha, "main"))
        code, _, err = self.check()
        self.assertEqual(code, 2)
        self.assertIn("40-character", err)

    def test_missing_baseline_file(self):
        (self.root / "UPSTREAM_BASELINE.toml").unlink()
        self.assertEqual(self.check()[0], 2)


class DerivedFromUpstream(Fixture):
    """A copy of an upstream file is upstream-derived, never owner-added."""

    def test_exact_copy_is_unchanged_and_not_owner_added(self):
        write(self.root, "src/copy_of_b.kt", (self.root / "src/b.kt").read_bytes())
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 0, out)
        self.assertNotIn("OWNER-ADDED", out)
        _, listing, _ = self.check("--list")
        self.assertIn("unchanged  src/copy_of_b.kt (from src/b.kt, copy)", listing)

    def test_exact_copy_with_owner_header_is_modified_not_owner_added(self):
        write(self.root, "src/copy_of_b.kt", OWNER_HEADER + UP_HEADER + "class B\n")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[MODIFIED-NOT-LISTED] src/copy_of_b.kt", out)
        self.assertIn("copied from src/b.kt", out)
        self.assertNotIn("OWNER-ADDED", out)
        self.assertNotIn("needs '" + COPY, out)

    def test_copy_with_edits_is_modified(self):
        write(self.root, "docs/guide2.md", "# Guide\n" + "line\n" * 30 + "extra\n")
        self.commit()
        code, out, _ = self.check()
        self.assertEqual(code, 1)
        self.assertIn("[MODIFIED-NOT-LISTED] docs/guide2.md", out)
        self.assertIn("copied from docs/guide.md", out)
        self.assertNotIn("OWNER-ADDED", out)
        code, out, _ = self.check("--fix")
        self.assertIn('"docs/guide2.md"', self.reuse_text())
        self.assertNotIn("OWNER-ADDED", out)

    def test_copy_cannot_be_laundered_with_an_owner_header(self):
        write(self.root, "docs/guide2.md", OWNER_HEADER.replace("//", "#") + "# Guide\n" + "line\n" * 30)
        self.commit()
        self.check("--fix")
        self.commit()
        _, listing, _ = self.check("--list")
        self.assertIn("modified   docs/guide2.md (from docs/guide.md, copy)", listing)

    def test_low_similarity_rename_is_still_derived(self):
        git(self.root, "mv", "docs/guide.md", "docs/other.md")
        write(self.root, "docs/other.md", "# Guide\n" + "line\n" * 15 + "".join(f"fresh unrelated sentence {i}\n" for i in range(4)))
        self.commit()
        _, listing, _ = self.check("--list")
        self.assertIn("modified   docs/other.md (from docs/guide.md", listing)

    def test_unrelated_added_file_is_still_owner_added(self):
        write(self.root, "src/new.kt", "totally different words here\n" * 5)
        self.commit()
        code, out, _ = self.check()
        self.assertIn("[OWNER-ADDED-NO-LICENSE] src/new.kt", out)

    def test_empty_file_is_not_a_copy(self):
        write(self.root, "empty_up.txt", b"")
        git(self.root, "add", "-A")
        self.commit()
        _, listing, _ = self.check("--list")
        self.assertNotIn("copy", listing.split("empty_up.txt")[-1].splitlines()[0])


class Markers(Fixture):
    def broken(self, text):
        write(self.root, "REUSE.toml", text)
        self.commit()
        before = self.reuse_text()
        for args in ((), ("--fix",)):
            code, out, err = self.check(*args)
            self.assertEqual(code, 2, (args, out, err))
            self.assertEqual(before, self.reuse_text(), "nothing may be written")
        return err

    def test_end_before_begin(self):
        t = self.reuse_text()
        b, e = chk.BEGIN_MARKER, chk.END_MARKER
        t = t.replace(b, "@@B").replace(e, b).replace("@@B", e)
        self.assertIn("before the BEGIN", self.broken(t))

    def test_second_pair(self):
        t = self.reuse_text() + f"\n{chk.BEGIN_MARKER}\n{chk.END_MARKER}\n"
        self.assertIn("exactly one", self.broken(t))

    def test_indented_marker(self):
        t = self.reuse_text().replace(chk.BEGIN_MARKER, "  " + chk.BEGIN_MARKER)
        self.assertIn("column 0", self.broken(t))

    def test_only_one_marker(self):
        t = self.reuse_text().replace(chk.END_MARKER + "\n", "")
        self.assertIn("exactly one", self.broken(t))


class PathsAndIndex(Fixture):
    def test_unusual_paths_give_valid_toml(self):
        names = ["src/emoji \U0001F600.kt", 'src/quo"te.kt', "src/tab\tname.kt"]
        for n in names:
            write(self.root, n, UP_HEADER + NOTICE + "class X\n")
        self.commit()
        # not upstream: they are owner-added, so they only need to survive --fix and parse again
        write(self.root, "src/a.kt", (self.root / "src/a.kt").read_text() + "// more\n")
        self.commit()
        git(self.root, "mv", "docs/guide.md", "docs/emoji \U0001F600 \"q\".md")
        write(self.root, "docs/emoji \U0001F600 \"q\".md", "# Guide\n" + "line\n" * 30 + "extra\n")
        self.commit()
        code, out, err = self.check("--fix")
        self.assertNotEqual(code, 2, err)
        import tomllib
        data = tomllib.loads(self.reuse_text())
        listed = [p for a in data["annotations"] for p in (a["path"] if isinstance(a["path"], list) else [a["path"]])]
        self.assertIn('docs/emoji \U0001F600 "q".md', listed)

    def test_non_utf8_path_exits_2(self):
        write(self.root, os.fsdecode(b"src/bad\xff.kt"), "x\n")
        self.commit()
        code, out, err = self.check()
        self.assertEqual(code, 2, out + err)
        self.assertIn("not valid UTF-8", err)

    def test_unresolved_conflict_exits_2(self):
        git(self.root, "checkout", "-q", "-b", "side")
        write(self.root, "src/b.kt", "side\n")
        self.commit("side")
        git(self.root, "checkout", "-q", "-")
        write(self.root, "src/b.kt", "main\n")
        self.commit("main")
        proc = subprocess.run(["git", "-C", str(self.root), "merge", "side"], capture_output=True, env=ENV)
        self.assertNotEqual(proc.returncode, 0)
        code, out, err = self.check()
        self.assertEqual(code, 2)
        self.assertIn("unresolved merge conflicts", err)

    def test_unstaged_edit_warns_and_is_not_checked(self):
        write(self.root, "src/b.kt", UP_HEADER + "class B2\n")  # edited, not staged
        code, out, err = self.check()
        self.assertEqual(code, 0, out)
        self.assertIn("differ from the index", err)
        self.assertIn("src/b.kt", err)

    def test_clean_tree_has_no_warning(self):
        self.assertEqual(self.check()[2], "")


class Helpers(unittest.TestCase):
    def test_glob(self):
        self.assertTrue(chk.matches_any("a/b/c.txt", ["**"]))
        self.assertTrue(chk.matches_any("a/b/c.txt", ["a/**"]))
        self.assertTrue(chk.matches_any("c.txt", ["**/c.txt"]))
        self.assertTrue(chk.matches_any("x/y/c.txt", ["**/c.txt"]))
        self.assertTrue(chk.matches_any("fonts/A-1.woff2", ["fonts/A-*.woff2"]))
        self.assertFalse(chk.matches_any("fonts/sub/A-1.woff2", ["fonts/A-*.woff2"]))
        self.assertFalse(chk.matches_any("a/b.txt", ["b.txt"]))

    def test_is_commentable(self):
        self.assertTrue(chk.is_commentable(".gitignore", b"x\n"))
        self.assertTrue(chk.is_commentable("Android/src/.gitignore", b"x\n"))
        self.assertTrue(chk.is_commentable(".gitattributes", b"x\n"))
        self.assertTrue(chk.is_commentable("src/a.kt", b"x\n"))
        self.assertFalse(chk.is_commentable("config.json", b"{}\n"))
        self.assertFalse(chk.is_commentable(".gitkeep", b""))

    def test_license_ids(self):
        self.assertEqual(chk.license_ids("MIT AND AGPL-3.0-or-later"), {"MIT", "AGPL-3.0-or-later"})

    def test_toml_string(self):
        import tomllib
        for text in ["plain", 'a"b', "a\\b", "\U0001F600 x", "tab\there", "\x7f", "e\u00e9"]:
            self.assertEqual(tomllib.loads("k = " + chk.toml_string(text) + "\n")["k"], text)


if __name__ == "__main__":
    unittest.main()
