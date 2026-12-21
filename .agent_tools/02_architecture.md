<!-- SPDX-FileCopyrightText: 2026 DesignForFailure -->
<!-- SPDX-License-Identifier: AGPL-3.0-or-later -->
# 02 Architecture (Strict)

## Invariant Rule
Compatibility and behavior contracts the profile lists under `Invariants` are binding. Refactors **MUST NOT** break existing consumers of them.

## Layer Separation Rule
- The profile's `Layers` field names each layer or boundary and what it owns.
- If it is `none`, keep the structure you find and do not invent new boundaries.

### Guardrails
- A module must not take on responsibilities that the profile assigns to another layer.
- Keep cross-layer boundaries explicit and minimal.
- A change that moves a boundary needs a decision record when the profile's `Decision records` is not `none`.
