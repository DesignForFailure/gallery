// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tokens and skill secrets live in the app's files, so they must stay out of backups. */
class BackupPolicyTest {
  private val main = File("src/main")

  @Test
  fun manifestTurnsBackupOff() {
    val manifest = File(main, "AndroidManifest.xml").readText()
    assertTrue(manifest.contains("android:allowBackup=\"false\""))
    assertFalse(manifest.contains("android:allowBackup=\"true\""))
  }

  @Test
  fun backupRulesExcludeTheFilesDomain() {
    for (name in listOf("backup_rules.xml", "data_extraction_rules.xml")) {
      val text = File(main, "res/xml/$name").readText()
      assertTrue("$name must exclude domain=file", text.contains("<exclude domain=\"file\" path=\".\" />"))
    }
  }
}
