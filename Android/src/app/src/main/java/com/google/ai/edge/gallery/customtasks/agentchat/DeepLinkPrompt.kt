// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.customtasks.agentchat

/**
 * A prompt that arrives through a deep link. MainActivity is exported, so any app can fire a link
 * with a prompt in it, and the agent can run tools for that prompt. The user therefore approves the
 * whole text, never a cut-down version of it: [shownText] is what the approval dialog displays and
 * [textToSend] is what the agent receives, and both are the same string.
 */
object DeepLinkPrompt {
  /** Longest prompt a link may carry. A longer one is refused and nothing reaches the agent. */
  const val MAX_LENGTH = 4000

  /** What the user is asked about, or null when the link carries no prompt. */
  sealed interface Review {
    val query: String

    /** The whole prompt, ready to be shown (in a scrollable view) and then sent unchanged. */
    data class Approvable(override val query: String) : Review {
      val length: Int
        get() = query.length
    }

    /** The prompt is over [MAX_LENGTH]: it is refused before the user is asked and before the agent sees it. */
    data class TooLong(override val query: String) : Review {
      val length: Int
        get() = query.length
    }
  }

  fun review(query: String?): Review? =
    when {
      query.isNullOrEmpty() -> null
      query.length > MAX_LENGTH -> Review.TooLong(query)
      else -> Review.Approvable(query)
    }

  /** The text the approval dialog shows: the complete prompt. */
  fun shownText(review: Review.Approvable): String = review.query

  /**
   * The text to send to the agent, or null when nothing may be sent: the link has no prompt, the
   * prompt is over the limit or the user approved a different prompt ([approvedQuery] is the exact
   * prompt the user approved, or null). When it is not null it is exactly [shownText] for the same
   * prompt.
   */
  fun textToSend(query: String?, approvedQuery: String?): String? =
    when (val review = review(query)) {
      is Review.Approvable -> if (approvedQuery == review.query) shownText(review) else null
      else -> null
    }
}
