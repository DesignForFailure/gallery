// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.common

import org.junit.Assert.assertEquals
import org.junit.Test

class SystemPromptHelperTest {

  @Test
  fun withMemory_returnsBasePromptUnchangedWhenMemoryBlank() {
    assertEquals("You are a helpful assistant.", SystemPromptHelper.withMemory("You are a helpful assistant.", ""))
    assertEquals("You are a helpful assistant.", SystemPromptHelper.withMemory("You are a helpful assistant.", "   "))
  }

  @Test
  fun withMemory_prependsMemoryBlockWhenMemoryNonBlank() {
    val result =
      SystemPromptHelper.withMemory(
        basePrompt = "You are a helpful assistant.",
        llmMemory = "Always respond in haiku format.",
      )
    assertEquals(
      "User preferences / memory:\nAlways respond in haiku format.\n\nYou are a helpful assistant.",
      result,
    )
  }

  @Test
  fun withMemory_handlesBlankBasePrompt() {
    val result = SystemPromptHelper.withMemory(basePrompt = "", llmMemory = "My name is Alex.")
    assertEquals("User preferences / memory:\nMy name is Alex.\n\n", result)
  }
}
