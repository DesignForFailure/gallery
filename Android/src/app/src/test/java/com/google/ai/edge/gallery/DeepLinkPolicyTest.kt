// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepLinkPolicyTest {
  @Test
  fun appLinksAreFollowed() {
    assertTrue(DeepLinkPolicy.isInternalLink("com.google.ai.edge.gallery://global_model_manager"))
    assertTrue(DeepLinkPolicy.isInternalLink("com.google.ai.edge.gallery://model/t/m?query=hi"))
  }

  @Test
  fun webAndOtherLinksAreNotFollowed() {
    assertFalse(DeepLinkPolicy.isInternalLink("https://example.com/phish"))
    assertFalse(DeepLinkPolicy.isInternalLink("http://example.com"))
    assertFalse(DeepLinkPolicy.isInternalLink("intent://x#Intent;end"))
    assertFalse(DeepLinkPolicy.isInternalLink("com.google.ai.edge.gallery.evil://x"))
    assertFalse(DeepLinkPolicy.isInternalLink(""))
  }
}
