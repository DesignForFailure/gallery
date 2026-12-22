// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.ui.common

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalSkillFilesTest {
  private val filesDir: File = Files.createTempDirectory("files").toFile().canonicalFile

  @Test
  fun importedSkillFilesAreServed() {
    assertEquals(
      File(filesDir, "skills/my-skill/index.html"),
      LocalSkillFiles.resolve(filesDir, "/skills/my-skill/index.html"),
    )
  }

  @Test
  fun otherFilesOfThePrivateStorageAreNotServed() {
    assertNull(LocalSkillFiles.resolve(filesDir, "/datastore/user_data.pb"))
    assertNull(LocalSkillFiles.resolve(filesDir, "/scheduled_notifications.pb"))
    assertNull(LocalSkillFiles.resolve(filesDir, "/"))
  }

  @Test
  fun traversalOutOfTheSkillsDirectoryIsNotServed() {
    assertNull(LocalSkillFiles.resolve(filesDir, "/skills/../datastore/user_data.pb"))
    assertNull(LocalSkillFiles.resolve(filesDir, "/skills/x/../../datastore/user_data.pb"))
    assertNull(LocalSkillFiles.resolve(filesDir, "/skills-other/x"))
    assertNull(LocalSkillFiles.resolve(filesDir, "/skills"))
  }
}
