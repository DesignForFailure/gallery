// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.ui.common.tos

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every legal text the licenses screen lists must exist in the repository, where the build copies it from. */
class LegalDocumentsTest {
  private val repoRoot: File =
    generateSequence(File("").absoluteFile) { it.parentFile }
      .first { File(it, "NOTICE").isFile && File(it, "LICENSES").isDirectory }

  private fun source(assetName: String): File =
    listOf(File(repoRoot, assetName), File(repoRoot, "LICENSES/$assetName")).first { it.isFile }

  @Test
  fun everyListedDocumentExistsAndIsNotEmpty() {
    for (doc in LegalDocuments.documents.filter { !it.generated }) {
      assertTrue("${doc.assetName} is empty", source(doc.assetName).length() > 100)
    }
  }

  @Test
  fun generatedDocumentsAreTheOnesTheBuildWrites() {
    val generated = LegalDocuments.documents.filter { it.generated }.map { it.assetName }.toSet()
    assertEquals(
      setOf(LegalDocuments.THIRD_PARTY_NOTICES, LegalDocuments.LITERT_LM_NOTICES),
      generated,
    )
    // The build's manifest names the dependency-carried notice file under this exact asset name.
    val manifest = File(repoRoot, "third_party_notices/manifest.txt").readText()
    assertTrue(manifest.contains(LegalDocuments.LITERT_LM_NOTICES))
  }

  @Test
  fun everyTextInTheNoticesManifestExistsWithACopyrightLine() {
    val manifest = File(repoRoot, "third_party_notices/manifest.txt").readLines()
    val files =
      manifest
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .map { it.split("|").map { part -> part.trim() } }
        .filter { !it[1].startsWith("@") }
        .map { it[1] }
    assertTrue(files.isNotEmpty())
    for (name in files) {
      val text = File(repoRoot, "third_party_notices/$name").readText()
      assertTrue("$name has no copyright line", text.contains("copyright", ignoreCase = true))
    }
  }

  @Test
  fun assetNamesAreUnique() {
    val names = LegalDocuments.documents.map { it.assetName }
    assertEquals(names.size, names.toSet().size)
  }

  @Test
  fun agplTextIsTheLicenseOfTheFork() {
    val text = source("AGPL-3.0-or-later.txt").readText()
    assertTrue(text.contains("GNU AFFERO GENERAL PUBLIC LICENSE"))
  }

  @Test
  fun sourceOfferNamesTheRepositoryAndTheBuildCommit() {
    val text = source("SOURCE_OFFER.txt").readText()
    assertTrue(text.contains("https://github.com/DesignForFailure/gallery"))
    assertTrue(text.contains("Build commit"))
  }
}
