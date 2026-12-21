<!-- SPDX-FileCopyrightText: 2026 DesignForFailure -->
<!-- SPDX-License-Identifier: AGPL-3.0-or-later -->
# Agent Entry Point (Strict)

Before starting any task, an agent **MUST** read `.agent_tools/06_project_profile.md`, `.agent_tools/07_project_memory.md` and the relevant rule file(s) in `.agent_tools/`.

## Required Routing
- Repository-specific values (commands, license, languages, boundaries, invariants, documentation and logging modes): `.agent_tools/06_project_profile.md`
- What an agent must know that the code doesn't say (gotchas, decisions, non-obvious facts): `.agent_tools/07_project_memory.md`
- Global constraints: `.agent_tools/00_master_directives.md`
- Coding style: `.agent_tools/01_style_guide.md`
- Architecture boundaries: `.agent_tools/02_architecture.md`
- Validation requirements: `.agent_tools/03_testing_rules.md`
- Documentation maintenance: `.agent_tools/04_doc_updater.md`
- Session log protocol: `.agent_tools/05_session_log.md`

## Repository Mapping Rule
- If the profile names a tree file, use the repository tree in it as the primary map for project structure before manually traversing directories. If any task adds, moves, renames, or deletes files/directories, the same task **MUST** update that tree (process: `.agent_tools/04_doc_updater.md`).
- If the profile sets the tree file to `none`, map the repository with `git ls-files --cached --others --exclude-standard | sort` instead; there is no tree to maintain.

## Read Budget
- Read the session log and the changelog only as `.agent_tools/05_session_log.md` and `.agent_tools/04_doc_updater.md` describe (recent entries and `## [Unreleased]`), never in full.
- `.agent_tools/07_project_memory.md` is short by design and is read in full.

## Non-Negotiable Completion Rule
After finishing any task, the agent **MUST** record it as `.agent_tools/05_session_log.md` describes for the profile's session-log mode. In `file` mode that means appending exactly one new line to `.agent_tools/05_session_log.md` in this exact format:

`- [YYYY-MM-DD] {File Changed}: {Technical Summary}`

No rewrites, no deletions, and no reordering of prior log entries are allowed. If the task taught you something the next agent needs to know, record it in `.agent_tools/07_project_memory.md` as that file describes.
