// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.ui.common

import java.io.File

/**
 * Which files of the app's private storage a skill page may load through the WebView asset URL.
 * Imported skills live under `<filesDir>/skills/`; everything else in the files directory (the
 * DataStore files with tokens and skill secrets, scheduled notifications) is not served.
 */
object LocalSkillFiles {
  const val SKILLS_DIR = "skills"

  /** Returns the file for the URL path [urlPath] (e.g. "/skills/x/index.html"), or null if it is not served. */
  fun resolve(filesDir: File, urlPath: String): File? {
    val skillsRoot = File(filesDir, SKILLS_DIR).canonicalFile
    val relative = urlPath.trimStart('/')
    if (relative != SKILLS_DIR && !relative.startsWith("$SKILLS_DIR/")) return null
    val target = File(filesDir, relative).canonicalFile
    if (!target.path.startsWith(skillsRoot.path + File.separator)) return null
    return target
  }
}
