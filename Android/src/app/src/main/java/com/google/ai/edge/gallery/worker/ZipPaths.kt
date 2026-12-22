// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.worker

import java.io.File
import java.io.IOException

/** Path checks for extracting archives. */
object ZipPaths {
  /**
   * Returns the file that the archive entry [entryName] extracts to inside [destDir], or throws
   * [IOException] when the name would leave [destDir] ("../x", symlink tricks in the existing
   * tree). An absolute name such as "/etc/passwd" does not throw: it is taken relative to
   * [destDir] ("destDir/etc/passwd"), so it stays inside. A zip entry name is attacker-controlled
   * data.
   */
  @Throws(IOException::class)
  fun resolveEntry(destDir: File, entryName: String): File {
    val root = destDir.canonicalFile
    val target = File(root, entryName).canonicalFile
    if (target != root && !target.path.startsWith(root.path + File.separator)) {
      throw IOException("Zip entry escapes the target directory")
    }
    return target
  }
}
