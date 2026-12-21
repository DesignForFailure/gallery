// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery

/** Which links the app accepts from the "deeplink" intent extra (set by notifications). */
object DeepLinkPolicy {
  const val SCHEME = "com.google.ai.edge.gallery"

  /**
   * Only the app's own deep links are followed. Web links are not opened on behalf of whoever sent
   * the intent: MainActivity is exported, so any app can set this extra.
   */
  fun isInternalLink(link: String): Boolean = link.startsWith("$SCHEME://")
}
