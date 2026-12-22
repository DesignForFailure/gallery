// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.common

import java.net.URI

/**
 * Decides whether a Hugging Face access token may be sent to a URL. Model URLs come from a list that
 * is fetched at run time, so a URL is data from outside: a prefix test such as
 * `startsWith("https://huggingface.co")` also matches `https://huggingface.co.example.net/...` and
 * `https://huggingface.co@example.net/...`.
 */
object HuggingFaceHost {
  const val HOST = "huggingface.co"

  /** True only for an `https` URL whose host is exactly [HOST], without user info. */
  fun isTokenTarget(url: String?): Boolean {
    if (url == null) return false
    val uri =
      try {
        URI(url)
      } catch (e: Exception) {
        return false
      }
    return uri.scheme.equals("https", ignoreCase = true) &&
      uri.userInfo == null &&
      uri.host.equals(HOST, ignoreCase = true) &&
      (uri.port == -1 || uri.port == 443)
  }
}
