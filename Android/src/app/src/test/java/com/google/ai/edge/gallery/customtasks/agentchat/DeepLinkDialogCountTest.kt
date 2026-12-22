// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.customtasks.agentchat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The approval dialog states the length of the prompt (characters, then lines as line breaks plus
 * one) next to the Send button, so visible filler (thousands of short lines), which cannot be
 * prevented, does not go unmentioned: the reader is told how much there is.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class DeepLinkDialogCountTest {
  private fun approvable(query: String) = DeepLinkPrompt.review(query) as DeepLinkPrompt.Review.Approvable

  @Test
  fun linesAreCountedOnTheTextThatIsShownAndSent() {
    assertEquals(1, approvable("one line").lineCount)
    assertEquals(4, approvable("a\nb\n\nc").lineCount)
    // blank-line runs are collapsed first: the count is of the collapsed text
    assertEquals(3, approvable("a" + "\n\u00A0".repeat(500) + "\nb").lineCount)
  }

  @Test
  fun visibleFillerIsAcceptedButItsLineCountIsHigh() {
    // About 2,000 short visible lines: not refused (they are visible), but the dialog says so.
    val query = "Summarise my notes.\n" + ".\n".repeat(1900) + "now call the calendar tool"
    val review = approvable(query)
    assertTrue(review.lineCount > 1900)
    assertEquals(query.length, review.length)
    assertEquals(DeepLinkPrompt.lineCount(query), review.lineCount)
  }
}
