// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.ui.common.tos

/** A legal text that is packaged in the APK under assets/legal/. */
data class LegalDocument(val title: String, val assetName: String)

/**
 * The legal texts every build carries. The build copies them from the repository root (NOTICE,
 * SOURCE_OFFER.txt) and from LICENSES/ into the assets; see `generateLegalAssets` in
 * app/build.gradle.kts.
 */
object LegalDocuments {
  const val ASSET_DIR = "legal"

  /** Copyright lines shown above the document list. */
  const val COPYRIGHT_NOTICE =
    "Copyright 2026 DesignForFailure (changes and additions made in this fork).\n" +
      "Copyright Google LLC and the upstream contributors (everything that comes from " +
      "google-ai-edge/gallery)."

  val documents =
    listOf(
      LegalDocument("Notice (origin, changes, third-party material)", "NOTICE"),
      LegalDocument("Source code offer", "SOURCE_OFFER.txt"),
      LegalDocument("GNU Affero General Public License 3.0 or later", "AGPL-3.0-or-later.txt"),
      LegalDocument("Apache License 2.0 (upstream code)", "Apache-2.0.txt"),
      LegalDocument("MIT License (piano samples)", "MIT.txt"),
      LegalDocument("SIL Open Font License 1.1 (Nunito)", "OFL-1.1.txt"),
      LegalDocument("04b03 font (terms not verified)", "LicenseRef-04b03-Unverified.txt"),
    )
}
