// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.customtasks.agentchat

/**
 * A prompt that arrives through a deep link. MainActivity is exported, so any app can fire a link
 * with a prompt in it, and the agent can run tools for that prompt. The user therefore approves the
 * whole text, never a cut-down version of it: [shownText] is what the approval dialog displays and
 * [textToSend] is what the agent receives, and both are the same string.
 *
 * Text that cannot be seen as it is sent is not approvable. A prompt containing characters that
 * render as nothing or reorder what is shown (format characters, Unicode tag
 * characters, bidirectional overrides and isolates, private-use, unassigned and unpaired
 * surrogate code points, control characters other than newline and tab, and a few invisible
 * filler letters) is REFUSED, not stripped: removing such characters could change what a prompt
 * means, so the person is told and nothing reaches the agent. The only change made to an accepted
 * prompt is collapsing runs of blank lines to one blank line, and that is done before the prompt
 * is shown, so the dialog, the character count and the text sent are all the collapsed text.
 *
 * Exception: joining characters (zero-width joiner and non-joiner, emoji variation selectors and
 * the tags of three flags) are accepted where they do a job, see [JoiningCharacters]; the dialog
 * says how many the prompt holds.
 */
object DeepLinkPrompt {
  /** Longest prompt a link may carry, counted after blank lines are collapsed. */
  const val MAX_LENGTH = 4000

  /** Why a prompt was refused as not fully visible. */
  enum class Reason(val label: String) {
    BIDI_CONTROL("bidirectional control characters"),
    TAG_CHARACTER("Unicode tag characters"),
    FORMAT_CHARACTER("invisible format characters (such as zero-width characters)"),
    PRIVATE_USE("private-use characters"),
    UNASSIGNED("unassigned code points"),
    UNPAIRED_SURROGATE("broken text encoding"),
    CONTROL_CHARACTER("control characters"),
    LINE_SEPARATOR("line or paragraph separators"),
    INVISIBLE_FILLER("invisible filler characters"),
    JOINER_CONTEXT("zero-width joiners that do not join anything"),
    VARIATION_SELECTOR("variation selectors that are not attached to an emoji"),
    TOO_MANY_JOINERS("too many joining characters"),
  }

  /** What the user is asked about, or null when the link carries no prompt. */
  sealed interface Review {
    /** Approvable: the exact text shown and sent. Otherwise the text as it arrived. */
    val query: String

    /**
     * The whole prompt, collapsed of blank-line runs, shown (scrollable) and then sent unchanged.
     * [joiningCount] is the number of joining characters in it (zero-width joiners and
     * non-joiners, variation selectors, flag tags): they draw nothing of their own, so the dialog
     * tells the person how many there are.
     */
    data class Approvable(override val query: String, val joiningCount: Int = 0) : Review {
      val length: Int
        get() = query.length
    }

    /** The prompt is over [MAX_LENGTH]: it is refused before the user is asked and before the agent sees it. */
    data class TooLong(override val query: String) : Review {
      val length: Int
        get() = query.length
    }

    /** The prompt contains characters a person cannot see as sent: refused, never shown or sent. */
    data class Refused(override val query: String, val reasons: Set<Reason>) : Review {
      val length: Int
        get() = query.length
    }
  }

  private val BIDI_CONTROLS: Set<Int> =
    setOf(0x061C, 0x200E, 0x200F, 0x202A, 0x202B, 0x202C, 0x202D, 0x202E, 0x2066, 0x2067, 0x2068, 0x2069)

  /** Letters and marks that draw nothing (Hangul fillers, Braille blank, combining grapheme joiner, ...). */
  private val INVISIBLE_FILLERS: Set<Int> =
    setOf(0x034F, 0x115F, 0x1160, 0x17B4, 0x17B5, 0x2800, 0x3164, 0xFFA0)

  /** The reasons a code point cannot be allowed, or null when it can. */
  private fun reasonFor(cp: Int): Reason? {
    if (cp == '\n'.code || cp == '\t'.code) return null
    if (cp in BIDI_CONTROLS) return Reason.BIDI_CONTROL
    // Joiners, variation selectors and flag tags are checked in context by JoiningCharacters.
    if (JoiningCharacters.isContextual(cp)) return null
    if (cp in 0xE0000..0xE007F) return Reason.TAG_CHARACTER
    // Variation selectors supplement: used to hide data behind a visible character.
    if (cp in 0xE0100..0xE01EF) return Reason.INVISIBLE_FILLER
    if (cp in INVISIBLE_FILLERS) return Reason.INVISIBLE_FILLER
    return when (Character.getType(cp).toByte()) {
      Character.FORMAT -> Reason.FORMAT_CHARACTER
      Character.PRIVATE_USE -> Reason.PRIVATE_USE
      Character.UNASSIGNED -> Reason.UNASSIGNED
      Character.SURROGATE -> Reason.UNPAIRED_SURROGATE
      Character.CONTROL -> Reason.CONTROL_CHARACTER
      Character.LINE_SEPARATOR,
      Character.PARAGRAPH_SEPARATOR -> Reason.LINE_SEPARATOR
      else -> null
    }
  }

  /** What was found in a prompt: why it cannot be shown as sent, and how many joining characters it holds. */
  class Inspection(val reasons: Set<Reason>, val joiningCount: Int)

  /** Looks at every code point of [text]; the reasons are empty when it is fully visible. */
  fun inspect(text: String): Inspection {
    val found = linkedSetOf<Reason>()
    var contextual = false
    var i = 0
    while (i < text.length) {
      val cp = text.codePointAt(i)
      reasonFor(cp)?.let { found.add(it) }
      if (JoiningCharacters.isContextual(cp)) contextual = true
      i += Character.charCount(cp)
    }
    if (!contextual) return Inspection(found, 0)
    val joining = JoiningCharacters.check(text)
    found.addAll(joining.reasons)
    return Inspection(found, joining.joiningCount)
  }

  /** Every reason the prompt cannot be shown as it is sent; empty when it is fully visible. */
  fun invisibleReasons(text: String): Set<Reason> = inspect(text).reasons

  /**
   * Collapses every run of two or more blank lines (lines with nothing or only spaces/tabs) to one
   * empty line. Linear in the length of the text (no regular expression, so no stack overflow on a
   * long run).
   */
  fun collapseBlankLines(text: String): String {
    val lines = text.split('\n')
    val out = ArrayList<String>(lines.size)
    var i = 0
    while (i < lines.size) {
      var j = i
      while (j < lines.size && lines[j].isBlankLine()) j++
      when {
        j - i >= 2 -> {
          out.add("")
          i = j
        }
        j - i == 1 -> {
          out.add(lines[i])
          i = j
        }
        else -> {
          out.add(lines[i])
          i++
        }
      }
    }
    return out.joinToString("\n")
  }

  private fun String.isBlankLine(): Boolean = all { it == ' ' || it == '\t' }

  fun review(query: String?): Review? {
    if (query.isNullOrEmpty()) return null
    // Collapsing only removes blank lines, never a character that could be refused, and a joining
    // character never sits beside a line break, so the collapsed text is the one that is inspected:
    // what is analysed, counted, shown and sent are the same string.
    val collapsed = collapseBlankLines(query)
    val inspection = inspect(collapsed)
    if (inspection.reasons.isNotEmpty()) return Review.Refused(query, inspection.reasons)
    return when {
      collapsed.isBlank() -> null
      collapsed.length > MAX_LENGTH -> Review.TooLong(collapsed)
      else -> Review.Approvable(collapsed, inspection.joiningCount)
    }
  }

  /** The text the approval dialog shows: the complete prompt, exactly what will be sent. */
  fun shownText(review: Review.Approvable): String = review.query

  /**
   * The text to send to the agent, or null when nothing may be sent: the link has no prompt, the
   * prompt is over the limit or refused, or the user approved a different prompt ([approvedQuery]
   * is the exact text the user approved, or null). When it is not null it is exactly [shownText]
   * for the same prompt.
   */
  fun textToSend(query: String?, approvedQuery: String?): String? =
    when (val review = review(query)) {
      is Review.Approvable -> if (approvedQuery == review.query) shownText(review) else null
      else -> null
    }
}
