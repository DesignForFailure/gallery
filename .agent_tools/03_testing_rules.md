<!-- SPDX-FileCopyrightText: 2026 DesignForFailure -->
<!-- SPDX-License-Identifier: AGPL-3.0-or-later -->
# 03 Testing Rules (Strict)

## Definition of Done (Mandatory)
A task is complete only after every command in the profile's `Quality checks` has been run and passes, and, when the profile's `License check command` is not `none`, that command passes too. If `Quality checks` is `none`, say so in the report instead of inventing checks.

## Required Reporting
- Agent final output **MUST** list each command actually run and whether it passed/failed.
- If any command cannot run due to environment limitations, report that explicitly with reason.
- If failures are pre-existing and unrelated, identify them clearly and avoid masking them.

## Merge Safety
Do not submit changes that introduce new lint, typing, license-check or test failures.
