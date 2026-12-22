// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HuggingFaceHostTest {
  @Test
  fun theRealHostOverHttpsGetsTheToken() {
    assertTrue(HuggingFaceHost.isTokenTarget("https://huggingface.co/org/model/resolve/abc/m.task?download=true"))
    assertTrue(HuggingFaceHost.isTokenTarget("https://HuggingFace.co/org/model"))
    assertTrue(HuggingFaceHost.isTokenTarget("https://huggingface.co:443/org/model"))
  }

  @Test
  fun lookAlikeHostsDoNot() {
    assertFalse(HuggingFaceHost.isTokenTarget("https://huggingface.co.example.net/model"))
    assertFalse(HuggingFaceHost.isTokenTarget("https://huggingface.coevil.net/model"))
    assertFalse(HuggingFaceHost.isTokenTarget("https://huggingface.co@example.net/model"))
    assertFalse(HuggingFaceHost.isTokenTarget("https://huggingface.co:secret@example.net/model"))
    assertFalse(HuggingFaceHost.isTokenTarget("https://evil.example/https://huggingface.co/"))
    assertFalse(HuggingFaceHost.isTokenTarget("https://cdn.huggingface.co/model"))
    assertFalse(HuggingFaceHost.isTokenTarget("https://huggingface.co:8443/model"))
  }

  @Test
  fun otherSchemesAndGarbageDoNot() {
    assertFalse(HuggingFaceHost.isTokenTarget("http://huggingface.co/model"))
    assertFalse(HuggingFaceHost.isTokenTarget("ftp://huggingface.co/model"))
    assertFalse(HuggingFaceHost.isTokenTarget("huggingface.co/model"))
    assertFalse(HuggingFaceHost.isTokenTarget("https://huggingface.co /model"))
    assertFalse(HuggingFaceHost.isTokenTarget(""))
    assertFalse(HuggingFaceHost.isTokenTarget(null))
  }
}
