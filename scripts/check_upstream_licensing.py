#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 DesignForFailure
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Check that REUSE.toml and file headers match what a fork changed upstream.

The same file is kept, byte for byte, in the Feather-Quill and gallery
repositories. Per-repository settings live in UPSTREAM_BASELINE.toml.

Every tracked file is compared, by git blob hash, with the tree of the recorded
upstream commit and put in one class:

  unchanged   same blob as upstream (also an exact rename or an exact copy at another
              path). Keeps upstream's license.
  modified    different blob than upstream (also a rename or copy with edits, found with
              git's rename and copy detection at 30% similarity). Must be listed in the
              generated block of REUSE.toml with "<upstream> AND <owner>".
  owner-added not in upstream and not derived from an upstream file. Needs the owner's
              header or a REUSE.toml annotation.
  exempt      license texts and the globs named by `exempt` in the baseline file.

Upstream files that are gone are reported as deleted and do not fail the check.

Usage:
  scripts/check_upstream_licensing.py            check, exit 1 when something is wrong
  scripts/check_upstream_licensing.py --fix      rewrite only the generated block in REUSE.toml
  scripts/check_upstream_licensing.py --list     print the class of every file
  scripts/check_upstream_licensing.py --fetch    fetch the baseline commit first if it is missing

The check reads the git index, not the working tree: stage your changes first. It warns
about tracked files with unstaged edits and stops (exit 2) while merge conflicts are unresolved.

Exit status: 0 ok, 1 findings, 2 the check could not run (bad baseline, missing commit,
unresolved conflicts, damaged markers in REUSE.toml, a path that is not valid UTF-8).
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
import tomllib
from dataclasses import dataclass, field
from pathlib import Path

# Split so that this file does not contain a literal tag line of its own.
TAG_COPYRIGHT = "SPDX-" + "FileCopyrightText"
TAG_LICENSE = "SPDX-" + "License-Identifier"

EMPTY_BLOB = "e69de29bb2d1d6434b8b29ae775ad8c2e48c5391"
BASELINE_FILE = "UPSTREAM_BASELINE.toml"
REUSE_FILE = "REUSE.toml"
BEGIN_MARKER = "# BEGIN GENERATED modified-files block (scripts/check_upstream_licensing.py --fix)"
END_MARKER = "# END GENERATED modified-files block"

# Never classified: REUSE itself ignores these (license texts), see the README of REUSE.
# This also covers license texts in subdirectories, which are derived from upstream's text.
BUILTIN_EXEMPT = [f"**/{name}{suffix}" for name in ("LICENSE", "LICENCE", "COPYING") for suffix in ("", ".*", "-*")] + ["LICENSES/**"]

# Files that can hold a comment, so a modified one can carry a "Modified by" notice.
COMMENTABLE_SUFFIXES = {
    ".c", ".cc", ".cpp", ".cs", ".css", ".gradle", ".h", ".html", ".java", ".js",
    ".kt", ".kts", ".m", ".md", ".mjs", ".cjs", ".properties", ".proto", ".py",
    ".rs", ".scss", ".sh", ".svelte", ".swift", ".toml", ".ts", ".tsx", ".jsx",
    ".xml", ".yaml", ".yml",
}  # fmt: skip
# Dot-files without an extension that take "#" comments (their whole name is the "suffix").
COMMENTABLE_NAMES = {
    ".dockerignore", ".editorconfig", ".gitattributes", ".gitignore", ".npmignore", ".prettierignore",
}  # fmt: skip
NOTICE_SCAN_LINES = 80
HEADER_SCAN_BYTES = 8192
HEADER_SCAN_LINES = 40


class CheckError(Exception):
    """The check cannot run (bad baseline file, missing commit, git failure)."""


@dataclass
class Config:
    repository: str
    commit: str
    upstream_license: str
    owner_license: str
    owner_name: str
    modified_copyright: list[str]
    modified_notice: str = "required"
    exempt: list[str] = field(default_factory=list)

    @property
    def combined(self) -> str:
        return f"{self.upstream_license} AND {self.owner_license}"


@dataclass
class Entry:
    path: str
    oid: str
    status: str  # unchanged | modified | added | exempt
    renamed_from: str | None = None
    origin_kind: str = "renamed"  # renamed | copied: how renamed_from relates to this file


@dataclass
class Annotation:
    index: int
    paths: list[str]
    precedence: str
    copyrights: list[str]
    license: str


@dataclass
class Finding:
    code: str
    path: str
    message: str

    def __str__(self) -> str:
        return f"ERROR [{self.code}] {self.path}: {self.message}"


def as_list(value) -> list[str]:
    if value is None:
        return []
    return [value] if isinstance(value, str) else list(value)


def glob_to_regex(pattern: str) -> re.Pattern[str]:
    """REUSE.toml globs: ** crosses directories, * does not, \\ escapes."""
    out = []
    i = 0
    while i < len(pattern):
        if pattern.startswith("**/", i):
            out.append("(?:.*/)?")
            i += 3
        elif pattern.startswith("**", i):
            out.append(".*")
            i += 2
        elif pattern[i] == "*":
            out.append("[^/]*")
            i += 1
        elif pattern[i] == "\\" and i + 1 < len(pattern):
            out.append(re.escape(pattern[i + 1]))
            i += 2
        else:
            out.append(re.escape(pattern[i]))
            i += 1
    return re.compile("".join(out))


def matches_any(path: str, patterns: list[str]) -> bool:
    return any(glob_to_regex(p).fullmatch(path) for p in patterns)


def license_ids(expression: str) -> set[str]:
    tokens = re.findall(r"[A-Za-z0-9.+\-:]+", expression)
    return {t for t in tokens if t.upper() not in {"AND", "OR", "WITH"}}


def same_expression(a: str, b: str) -> bool:
    return a.split() == b.split()


class Git:
    def __init__(self, root: Path):
        self.root = root

    @staticmethod
    def decode_path(raw: bytes) -> str:
        try:
            return raw.decode("utf-8")
        except UnicodeDecodeError:
            raise CheckError(f"a tracked path is not valid UTF-8 and cannot be listed in REUSE.toml: {raw.decode('utf-8', errors='replace')!r}; rename it")

    def run(self, *args: str, check: bool = True) -> bytes:
        proc = subprocess.run(["git", "-C", str(self.root), *args], capture_output=True)
        if check and proc.returncode != 0:
            raise CheckError(f"git {' '.join(args)} failed: {proc.stderr.decode(errors='replace').strip()}")
        return proc.stdout if proc.returncode == 0 else b""

    def has_commit(self, commit: str) -> bool:
        return subprocess.run(
            ["git", "-C", str(self.root), "cat-file", "-e", f"{commit}^{{commit}}"], capture_output=True
        ).returncode == 0

    def tree(self, commit: str) -> dict[str, str]:
        out = {}
        for rec in self.run("ls-tree", "-r", "-z", commit).split(b"\0"):
            if not rec:
                continue
            meta, path = rec.split(b"\t", 1)
            mode, kind, oid = meta.decode().split()
            if kind == "blob":
                out[self.decode_path(path)] = oid
        return out

    def index(self) -> dict[str, str]:
        out = {}
        unmerged = []
        for rec in self.run("ls-files", "-s", "-z").split(b"\0"):
            if not rec:
                continue
            meta, path = rec.split(b"\t", 1)
            mode, oid, stage = meta.decode().split()
            if stage != "0":
                unmerged.append(self.decode_path(path))
            elif mode != "160000":  # submodule
                out[self.decode_path(path)] = oid
        if unmerged:
            unique = sorted(set(unmerged))
            raise CheckError(
                f"the index has unresolved merge conflicts in {len(unique)} path(s) (first: {unique[0]}); "
                "resolve and stage them (git add), then run the check again"
            )
        return out

    def unstaged(self, ignore: set[str]) -> list[str]:
        """Tracked files whose working-tree content differs from the index."""
        raw = self.run("diff-files", "--name-only", "--ignore-submodules", "-z")
        return sorted(p for p in (self.decode_path(r) for r in raw.split(b"\0") if r) if p not in ignore)

    def renames(self, commit: str) -> dict[str, tuple[str, int]]:
        """new path -> (old path, similarity percent, "renamed"|"copied"), index against the baseline.

        Copy detection looks at every baseline file (--find-copies-harder), not only the ones
        that changed, so a kept upstream file that is also copied is still found.
        """
        raw = self.run("diff-index", "--cached", "-M30%", "-C30%", "--find-copies-harder", "--raw", "-z", "--diff-filter=RC", commit)
        parts = raw.split(b"\0")
        out = {}
        i = 0
        while i + 2 < len(parts) and parts[i]:
            status = parts[i].split()[-1].decode()
            old, new = self.decode_path(parts[i + 1]), self.decode_path(parts[i + 2])
            out[new] = (old, int(status[1:] or 100), "copied" if status[0] == "C" else "renamed")
            i += 3
        return out

    def blobs(self, oids: list[str]) -> dict[str, bytes]:
        if not oids:
            return {}
        proc = subprocess.run(
            ["git", "-C", str(self.root), "cat-file", "--batch"],
            input="".join(f"{o}\n" for o in oids).encode(),
            capture_output=True,
        )
        data, pos, out = proc.stdout, 0, {}
        for oid in oids:
            nl = data.index(b"\n", pos)
            header = data[pos:nl].split()
            size = int(header[2])
            out[oid] = data[nl + 1 : nl + 1 + size]
            pos = nl + 1 + size + 1
        return out


def load_config(path: Path) -> Config:
    try:
        raw = tomllib.loads(path.read_text(encoding="utf-8"))
    except FileNotFoundError:
        raise CheckError(f"baseline file {path} not found")
    except tomllib.TOMLDecodeError as exc:
        raise CheckError(f"baseline file {path} is not valid TOML: {exc}")
    missing = [k for k in ("repository", "commit", "upstream_license", "owner_license", "owner_name", "modified_copyright") if k not in raw]
    if missing:
        raise CheckError(f"baseline file {path} lacks: {', '.join(missing)}")
    if not re.fullmatch(r"[0-9a-f]{40}", raw["commit"]):
        raise CheckError(f"baseline commit must be a full 40-character lowercase hash, got {raw['commit']!r}")
    notice = raw.get("modified_notice", "required")
    if notice not in ("required", "off"):
        raise CheckError("modified_notice must be 'required' or 'off'")
    return Config(
        repository=raw["repository"],
        commit=raw["commit"],
        upstream_license=raw["upstream_license"],
        owner_license=raw["owner_license"],
        owner_name=raw["owner_name"],
        modified_copyright=as_list(raw["modified_copyright"]),
        modified_notice=notice,
        exempt=as_list(raw.get("exempt")),
    )


def classify(git: Git, cfg: Config) -> tuple[list[Entry], list[str]]:
    base = git.tree(cfg.commit)
    index = git.index()
    renames = git.renames(cfg.commit)
    by_blob: dict[str, str] = {}
    for bpath in sorted(base):
        if base[bpath] != EMPTY_BLOB:
            by_blob.setdefault(base[bpath], bpath)
    exempt = BUILTIN_EXEMPT + cfg.exempt
    entries = []
    for path in sorted(index):
        oid = index[path]
        if matches_any(path, exempt):
            entries.append(Entry(path, oid, "exempt"))
        elif path in base:
            entries.append(Entry(path, oid, "unchanged" if base[path] == oid else "modified"))
        elif path in renames:
            old, score, kind = renames[path]
            entries.append(Entry(path, oid, "unchanged" if score == 100 else "modified", renamed_from=old, origin_kind=kind))
        elif oid in by_blob:  # same content as an upstream file at another path
            entries.append(Entry(path, oid, "unchanged", renamed_from=by_blob[oid], origin_kind="copied"))
        else:
            entries.append(Entry(path, oid, "added"))
    moved = {e.renamed_from for e in entries if e.renamed_from and e.origin_kind == "renamed"}
    deleted = sorted(p for p in base if p not in index and p not in moved and not matches_any(p, exempt))
    return entries, deleted


def find_markers(text: str) -> tuple[int, int] | None:
    """Line numbers of the BEGIN and END markers, or None when there are none.

    Exactly one BEGIN and one END, both at column 0, BEGIN first; anything else is a
    CheckError, so that neither the check nor --fix works on a damaged file.
    """
    begins, ends = [], []
    for n, line in enumerate(text.splitlines()):
        for marker, bucket in ((BEGIN_MARKER, begins), (END_MARKER, ends)):
            if line.strip() == marker:
                if line != marker:
                    raise CheckError(f"{REUSE_FILE} line {n + 1}: a generated-block marker must start at column 0, without indentation or trailing text")
                bucket.append(n)
    if not begins and not ends:
        return None
    if len(begins) != 1 or len(ends) != 1:
        raise CheckError(f"{REUSE_FILE} must hold exactly one BEGIN and one END marker of the generated block, found {len(begins)} BEGIN and {len(ends)} END; fix it by hand")
    if begins[0] > ends[0]:
        raise CheckError(f"{REUSE_FILE}: the END marker (line {ends[0] + 1}) comes before the BEGIN marker (line {begins[0] + 1}); fix it by hand")
    return begins[0], ends[0]


def read_annotations(reuse_path: Path) -> tuple[list[Annotation], int | None, list[str] | None]:
    """All annotations in file order; the index of the generated one; its paths."""
    if not reuse_path.exists():
        return [], None, None
    text = reuse_path.read_text(encoding="utf-8")
    try:
        data = tomllib.loads(text)
    except tomllib.TOMLDecodeError as exc:
        raise CheckError(f"{reuse_path.name} is not valid TOML: {exc}")
    annotations = [
        Annotation(
            i,
            as_list(a.get("path")),
            a.get("precedence", "closest"),
            as_list(a.get(TAG_COPYRIGHT)),
            a.get(TAG_LICENSE, ""),
        )
        for i, a in enumerate(data.get("annotations", []))
    ]
    lines = text.splitlines()
    found = find_markers(text)
    if found is None:
        return annotations, None, None
    begin, end = found
    before = sum(1 for ln in lines[:begin] if ln.strip() == "[[annotations]]")
    inside = sum(1 for ln in lines[begin:end] if ln.strip() == "[[annotations]]")
    if inside != 1:
        raise CheckError("the generated block in REUSE.toml must hold exactly one [[annotations]] table")
    return annotations, before, annotations[before].paths


def matching(annotations: list[Annotation], path: str) -> list[Annotation]:
    return [a for a in annotations if matches_any(path, a.paths)]


def header_tags(content: bytes) -> tuple[list[str], list[str]]:
    """(copyright texts, license expressions) of the SPDX tags in the leading lines of a file.

    Only lines that start with the tag after an optional comment marker count, and only the
    first contiguous block of them: a tag quoted in a sentence or a code example is not a header.
    """
    text = content[:HEADER_SCAN_BYTES].decode("utf-8", errors="replace")
    copyrights, licenses = [], []
    for line in text.splitlines()[:HEADER_SCAN_LINES]:
        found = False
        for tag, bucket in ((TAG_COPYRIGHT, copyrights), (TAG_LICENSE, licenses)):
            m = re.match(r"^\s*(?:#|//|/\*+|\*|<!--|--|;|%)*\s*" + tag + r":\s*(.*)$", line)
            if m:
                found = True
                value = re.sub(r"\s*(-->|\*/)\s*$", "", m.group(1)).strip()
                if value:
                    bucket.append(value)
        # The header is one block: stop at the first real line after it (a later tag in a
        # code example or in prose is not a header).
        if not found and (copyrights or licenses) and not re.match(r"^\s*(?:#|//|/\*+|\*+/?|<!--|-->|--|;|%)*\s*$", line):
            break
    return copyrights, licenses


def is_commentable(path: str, content: bytes) -> bool:
    name = path.rsplit("/", 1)[-1]
    suffix = "." + name.rsplit(".", 1)[-1].lower() if "." in name.lstrip(".") else ""
    return suffix in COMMENTABLE_SUFFIXES or name.lower() in COMMENTABLE_NAMES or content.startswith(b"#!")


def has_modified_notice(content: bytes, owner: str) -> bool:
    head = content.decode("utf-8", errors="replace").splitlines()[:NOTICE_SCAN_LINES]
    pattern = re.compile(r"Modified by\s+" + re.escape(owner), re.IGNORECASE)
    return any(pattern.search(line) for line in head)


def toml_string(value: str) -> str:
    """A TOML basic string for any text: non-ASCII stays as it is, only quote, backslash and
    control characters are escaped (json.dumps would write surrogate pairs, which TOML rejects)."""
    out = []
    for ch in value:
        if ch == '"':
            out.append('\\"')
        elif ch == "\\":
            out.append("\\\\")
        elif ord(ch) < 0x20 or ord(ch) == 0x7F:
            out.append(f"\\u{ord(ch):04X}")
        else:
            out.append(ch)
    return '"' + "".join(out) + '"'


def render_block(cfg: Config, paths: list[str]) -> str:
    lines = [BEGIN_MARKER, "[[annotations]]"]
    lines.append("# Upstream files that the fork changed: upstream license plus the fork's own license.")
    lines.append("# Rewritten by --fix from the comparison with the baseline commit. Do not edit by hand.")
    if paths:
        lines.append("path = [")
        lines.extend(f"  {toml_string(p)}," for p in paths)
        lines.append("]")
    else:
        lines.append("path = []")
    lines.append('precedence = "aggregate"')
    lines.append(f"{TAG_COPYRIGHT} = [" + ", ".join(toml_string(c) for c in cfg.modified_copyright) + "]")
    lines.append(f"{TAG_LICENSE} = {toml_string(cfg.combined)}")
    lines.append(END_MARKER)
    return "\n".join(lines) + "\n"


def rewrite_block(reuse_path: Path, cfg: Config, paths: list[str]) -> bool:
    """Replace only the text between the markers (appends a block when there is none)."""
    text = reuse_path.read_text(encoding="utf-8") if reuse_path.exists() else ""
    block = render_block(cfg, paths)
    lines = text.splitlines(keepends=True)
    found = find_markers(text)
    if found:
        b, e = found
        new = "".join(lines[:b]) + block + "".join(lines[e + 1 :])
    else:
        sep = "" if not text or text.endswith("\n\n") else ("\n" if text.endswith("\n") else "\n\n")
        new = text + sep + block
    if new == text:
        return False
    reuse_path.write_text(new, encoding="utf-8")
    return True


def check(root: Path, cfg: Config, entries: list[Entry], deleted: list[str]) -> list[Finding]:
    git = Git(root)
    annotations, block_index, listed = read_annotations(root / REUSE_FILE)
    findings: list[Finding] = []
    by_path = {e.path: e for e in entries}
    modified = [e for e in entries if e.status == "modified"]
    added = [e for e in entries if e.status == "added"]
    unchanged = [e for e in entries if e.status == "unchanged"]
    need = {e.oid for e in modified + added}
    blobs = git.blobs(sorted(need))
    owner_ids = license_ids(cfg.owner_license)
    up_ids = license_ids(cfg.upstream_license)

    # 1. The generated block against reality.
    if listed is None:
        findings.append(Finding("BLOCK-MISSING", REUSE_FILE, f"no generated block between the markers '{BEGIN_MARKER}' and '{END_MARKER}'; run --fix"))
        listed = []
    else:
        block = annotations[block_index]
        if not same_expression(block.license, cfg.combined):
            findings.append(Finding("BLOCK-EXPRESSION", REUSE_FILE, f"the generated block has license expression {block.license!r}, expected {cfg.combined!r}; run --fix"))
        for holder in cfg.modified_copyright:
            if holder not in block.copyrights:
                findings.append(Finding("BLOCK-HOLDER", REUSE_FILE, f"the generated block lacks the copyright holder {holder!r}; run --fix"))
    listed_set = set(listed)
    for p in sorted(listed_set):
        e = by_path.get(p)
        if e is None:
            findings.append(Finding("LISTED-MISSING", p, "listed as modified in REUSE.toml but the file no longer exists; run --fix"))
        elif e.status == "unchanged":
            findings.append(Finding("LISTED-UNCHANGED", p, "listed as modified in REUSE.toml but identical to upstream, so it keeps upstream's license only; run --fix"))
        elif e.status == "added":
            findings.append(Finding("LISTED-ADDED", p, "listed as modified in REUSE.toml but not an upstream file; it needs the owner's header or annotation instead; run --fix"))
        elif e.status == "exempt":
            findings.append(Finding("LISTED-EXEMPT", p, "listed as modified in REUSE.toml but exempt in the baseline file; remove it from one of them; run --fix"))

    # 2. Modified files.
    for e in modified:
        how = f" ({e.origin_kind} from {e.renamed_from})" if e.renamed_from else ""
        if e.path not in listed_set:
            findings.append(Finding("MODIFIED-NOT-LISTED", e.path, f"differs from upstream{how} but is not in the generated modified-files block of REUSE.toml, so it would be labelled {cfg.upstream_license}; run --fix"))
        else:
            later = [a for a in matching(annotations, e.path) if block_index is not None and a.index > block_index]
            for a in later:
                if not same_expression(a.license, cfg.combined):
                    findings.append(Finding("MODIFIED-OVERRIDDEN", e.path, f"a later REUSE.toml annotation (#{a.index + 1}, {a.license!r}) takes over from the combined expression {cfg.combined!r}"))
        content = blobs[e.oid]
        _copy, lic = header_tags(content)
        for expr in lic:
            if not license_ids(expr) <= (owner_ids | up_ids):
                findings.append(Finding("MODIFIED-HEADER", e.path, f"in-file license tag {expr!r} does not fit the combined expression {cfg.combined!r}"))
        if cfg.modified_notice == "required" and is_commentable(e.path, content) and not has_modified_notice(content, cfg.owner_name):
            findings.append(Finding("MODIFIED-NO-NOTICE", e.path, f"modified upstream file{how} lacks a 'Modified by {cfg.owner_name}, <year>: ...' notice in its first {NOTICE_SCAN_LINES} lines (Apache-2.0 section 4(b) style)"))

    # 3. Owner-added files.
    for e in added:
        content = blobs[e.oid]
        copy, lic = header_tags(content)
        ann = matching(annotations, e.path)
        last = ann[-1] if ann else None
        if lic and not (last and last.precedence == "override"):
            ok = len(lic) == 1 and same_expression(lic[0], cfg.owner_license) and any(cfg.owner_name in c for c in copy)
            where = "in-file header"
            got = f"{', '.join(lic)} / {', '.join(copy) or 'no copyright'}"
        else:
            ok = bool(last) and same_expression(last.license, cfg.owner_license) and any(cfg.owner_name in c for c in last.copyrights)
            where = "REUSE.toml annotation"
            got = f"{last.license!r} / {', '.join(last.copyrights) or 'no copyright'}" if last else "none"
        if not ok:
            findings.append(Finding("OWNER-ADDED-NO-LICENSE", e.path, f"added by the fork but its {where} is wrong or absent (found {got}); it needs '{TAG_COPYRIGHT}: <year> {cfg.owner_name}' and '{TAG_LICENSE}: {cfg.owner_license}' as a header, or a REUSE.toml annotation with the same values (a file with neither falls to the upstream catch-all)"))

    # 4. Unchanged files must not claim the owner's license.
    for e in unchanged:
        ann = matching(annotations, e.path)
        if ann and owner_ids & license_ids(ann[-1].license):
            findings.append(Finding("UNCHANGED-CLAIMED", e.path, f"identical to upstream but REUSE.toml annotation #{ann[-1].index + 1} claims {ann[-1].license!r}; upstream files keep upstream's license"))
    return findings


def summary(entries: list[Entry], deleted: list[str]) -> str:
    counts = {s: sum(1 for e in entries if e.status == s) for s in ("unchanged", "modified", "added", "exempt")}
    return (
        f"{counts['unchanged']} unchanged, {counts['modified']} modified, {counts['added']} owner-added, "
        f"{counts['exempt']} exempt, {len(deleted)} upstream files deleted"
    )


def ensure_baseline(git: Git, cfg: Config, fetch: bool) -> None:
    if git.has_commit(cfg.commit):
        return
    if not fetch:
        raise CheckError(f"baseline commit {cfg.commit} is not in this clone; fetch it with: git fetch --depth=1 {cfg.repository} {cfg.commit}  (or pass --fetch)")
    if not cfg.repository.startswith("https://"):
        raise CheckError("the baseline repository URL must start with https://")
    git.run("fetch", "--depth=1", "--no-tags", cfg.repository, cfg.commit)
    if not git.has_commit(cfg.commit):
        raise CheckError(f"baseline commit {cfg.commit} is still missing after fetching {cfg.repository}")


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--root", default=".", help="repository root (default: current directory)")
    ap.add_argument("--baseline", default=BASELINE_FILE, help="baseline file, relative to the root")
    ap.add_argument("--fix", action="store_true", help="rewrite the generated block of REUSE.toml, then check again")
    ap.add_argument("--list", action="store_true", help="print the class of every file and the deleted upstream files")
    ap.add_argument("--fetch", action="store_true", help="fetch the baseline commit when it is missing")
    args = ap.parse_args(argv)
    root = Path(args.root).resolve()
    try:
        git = Git(root)
        top = git.run("rev-parse", "--show-toplevel").decode().strip()
        if Path(top).resolve() != root:
            raise CheckError(f"{root} is not the top of a git work tree")
        cfg = load_config(root / args.baseline)
        ensure_baseline(git, cfg, args.fetch)
        entries, deleted = classify(git, cfg)
        reuse_text = (root / REUSE_FILE).read_text(encoding="utf-8") if (root / REUSE_FILE).exists() else ""
        find_markers(reuse_text)  # a damaged generated block stops everything before any write
        stale = git.unstaged({REUSE_FILE, args.baseline})
        if stale:
            more = f" and {len(stale) - 3} more" if len(stale) > 3 else ""
            print(
                f"warning: {len(stale)} tracked file(s) differ from the index ({', '.join(stale[:3])}{more}); "
                "the check reads the index, so stage them (git add) to have them checked",
                file=sys.stderr,
            )
        if args.fix:
            paths = sorted(e.path for e in entries if e.status == "modified")
            bad = [p for p in paths if re.search(r"[*?\[\]\\]", p)]
            if bad:
                raise CheckError(f"paths with glob characters cannot be listed safely: {bad[0]}")
            changed = rewrite_block(root / REUSE_FILE, cfg, paths)
            print(f"{REUSE_FILE}: generated block {'rewritten' if changed else 'already up to date'} ({len(paths)} modified files)")
        if args.list:
            for e in entries:
                extra = f" (from {e.renamed_from}{', copy' if e.origin_kind == 'copied' else ''})" if e.renamed_from else ""
                print(f"{e.status:10} {e.path}{extra}")
            for p in deleted:
                print(f"{'deleted':10} {p}")
        findings = check(root, cfg, entries, deleted)
    except (CheckError, UnicodeDecodeError) as exc:
        print(f"check_upstream_licensing: {exc}", file=sys.stderr)
        return 2
    for f in findings:
        print(f)
    print(f"baseline {cfg.commit[:12]} of {cfg.repository}: {summary(entries, deleted)}")
    if findings:
        print(f"FAILED: {len(findings)} finding(s). Run with --fix for the modified-files block; owner-added files need a header or annotation by hand.")
        return 1
    print("OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
