// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.ui.common.tos

/** A legal text that is packaged in the APK under assets/legal/. */
data class LegalDocument(
  val title: String,
  val assetName: String,
  /** True when the build generates the file (it is not in the repository). */
  val generated: Boolean = false,
)

/**
 * The legal texts every build carries. The build copies them from the repository root (NOTICE,
 * SOURCE_OFFER.txt) and from LICENSES/ into the assets; see `generateLegalAssets` in
 * app/build.gradle.kts. The third-party notices are generated from the packaged dependencies; see
 * `GenerateThirdPartyNotices` there and third_party_notices/ in the repository.
 */
object LegalDocuments {
  const val ASSET_DIR = "legal"

  /** Written by the generateThirdPartyNotices tasks from the dependencies the build packages. */
  const val THIRD_PARTY_NOTICES = "THIRD_PARTY_NOTICES.txt"
  const val LITERT_LM_NOTICES = "LiteRT-LM-THIRD_PARTY_NOTICE.txt"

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
      LegalDocument("Creative Commons CC0 1.0 (reactive-streams)", "CC0-1.0.txt"),
      LegalDocument(
        "Third-party notices (MIT, BSD, CC0 components)",
        THIRD_PARTY_NOTICES,
        generated = true,
      ),
      LegalDocument(
        "LiteRT-LM third-party notices (native libraries)",
        LITERT_LM_NOTICES,
        generated = true,
      ),
      LegalDocument("SIL Open Font License 1.1 (Nunito)", "OFL-1.1.txt"),
      LegalDocument("04b03 font (terms not verified)", "LicenseRef-04b03-Unverified.txt"),
      LegalDocument("Tiny Garden art and audio (credits; redistribution terms not verified)", "LicenseRef-tinygarden-Unverified.txt"),
    )
}
