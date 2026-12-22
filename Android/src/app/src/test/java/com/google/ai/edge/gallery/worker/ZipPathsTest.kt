// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.worker

import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ZipPathsTest {
  private val dest: File = Files.createTempDirectory("zip-dest").toFile().canonicalFile

  @Test
  fun plainAndNestedEntriesResolveInsideTheDestination() {
    assertEquals(File(dest, "model.bin"), ZipPaths.resolveEntry(dest, "model.bin"))
    assertEquals(File(dest, "a/b/c.txt"), ZipPaths.resolveEntry(dest, "a/b/c.txt"))
    assertEquals(File(dest, "dir"), ZipPaths.resolveEntry(dest, "dir/"))
  }

  @Test
  fun parentTraversalIsRejected() {
    assertThrows(IOException::class.java) { ZipPaths.resolveEntry(dest, "../evil.txt") }
    assertThrows(IOException::class.java) { ZipPaths.resolveEntry(dest, "a/../../evil.txt") }
  }

  @Test
  fun absolutePathsAreResolvedInsideTheDestination() {
    // File(dest, "/etc/x") would keep the root; the entry must still resolve inside dest.
    val resolved = ZipPaths.resolveEntry(dest, "/etc/passwd")
    assertEquals(File(dest, "etc/passwd"), resolved)
  }

  @Test
  fun siblingDirectoryWithSamePrefixIsRejected() {
    val sibling = dest.name + "-other"
    assertThrows(IOException::class.java) { ZipPaths.resolveEntry(dest, "../$sibling/x") }
  }
}
