<!-- SPDX-FileCopyrightText: 2026 DesignForFailure -->
<!-- SPDX-License-Identifier: AGPL-3.0-or-later -->
# 00 Master Directives (Strict)

## Purpose
These are repository-wide, non-negotiable directives for all AI Agent work. Every value specific to this repository (commands, layers, invariants, license, modes) lives in `.agent_tools/06_project_profile.md`; these rules refer to it and never restate it.

## Do-Not-Break Rules
1. **Invariants are mandatory.**
   - Everything the profile lists under `Invariants` **MUST** keep holding after every change.
   - If a task would break one, stop and propose the safest compliant alternative.
2. **Static checks are mandatory.**
   - New or modified code **MUST** satisfy the profile's type and lint checks.
   - Do not introduce avoidable loosely typed escapes (`Any`, `unknown`, blanket ignores) in languages that have a type checker.
3. **License compliance is mandatory.**
   - Do not remove or reword existing license, copyright or third-party notices.
   - Add the SPDX tags that `.agent_tools/01_style_guide.md` requires to every new file you write, when the profile's `SPDX identifier` is not `none`.
4. **Validation evidence is mandatory.**
   - Final task output **MUST** include the executed quality-check commands and their results (`.agent_tools/03_testing_rules.md`).

## Conflict Handling
If a request conflicts with these directives, the agent must provide the safest compliant alternative and not bypass the directive.
