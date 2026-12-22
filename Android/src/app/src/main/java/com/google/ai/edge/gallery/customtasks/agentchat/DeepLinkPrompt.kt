// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.customtasks.agentchat

import android.icu.lang.UCharacter
import android.icu.lang.UCharacterCategory
import android.icu.lang.UProperty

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
 * means, so the person is told and nothing reaches the agent. The only changes made to an accepted
 * prompt are (1) collapsing every run of two or more blank lines to one blank line, where a line is
 * blank when every code point in it is white space (spaces, tabs, no-break and ideographic spaces and
 * every other space separator), and (2) collapsing runs of white space inside a line: a run of more
 * than one non-ASCII space character becomes one ordinary space (except two ideographic spaces at the
 * start of a line, the Chinese paragraph indent), and a run of more than [MAX_SPACE_RUN] white-space
 * characters of any kind becomes one ordinary space. Both are done before the prompt is shown, so the
 * dialog, the counts and the text sent are all the collapsed text. Line and paragraph separators and
 * the other line-break controls (U+000B, U+000C, U+000D, U+0085, U+2028, U+2029) are refused, not
 * treated as blank lines: some renderers break lines at them, so they must not hide anywhere.
 *
 * Text made only of marks is refused as well: more than [MAX_MARKS] consecutive nonspacing or
 * enclosing marks (Unicode categories Mn and Me) draw over the text around them, and so is a mark
 * whose base is a white-space character (a mark needs a visible base). A prompt longer than
 * [WHITE_SPACE_MIN_LENGTH] characters in which white space other than single ASCII spaces and line
 * breaks makes up more than a quarter of the characters is refused too.
 *
 * Characters with no visible effect are removed, never sent: a ZWNJ between two Arabic-script
 * letters where it changes nothing on screen (Persian kar-ZWNJ-ha) and a zero-width space between
 * letters of Khmer, Thai, Lao or Burmese ([JoiningCharacters.clean]). This is done once before
 * analysis, counting, display and sending, so what is shown is still exactly what is sent, and the
 * dialog says how many were removed. Anywhere else those characters are refused.
 *
 * Exception: joining characters that do change the display (ZWJ and ZWNJ in the contexts of
 * [JoiningCharacters], emoji variation selectors and the tags of three flags) are accepted where
 * they do a job; the dialog says how many the prompt holds. All Unicode data comes from android.icu (ICU 69, Unicode 13, on Android 12), the same data
 * the unit tests use under Robolectric at SDK 31.
 */
object DeepLinkPrompt {
  /** Longest prompt a link may carry, counted after blank lines are collapsed. */
  const val MAX_LENGTH = 4000

  /**
   * Longest run of white-space characters kept inside a line (indentation, alignment, a pair of
   * ideographic spaces at the start of a Chinese paragraph). A longer run becomes one space.
   */
  const val MAX_SPACE_RUN = 8

  /** A prompt of at most this many characters is not checked for its share of unusual white space. */
  const val WHITE_SPACE_MIN_LENGTH = 200

  /** The Chinese paragraph indent: two ideographic spaces at the start of a line are kept. */
  private const val IDEOGRAPHIC_SPACE = 0x3000

  /**
   * Most consecutive nonspacing or enclosing marks accepted after one base. The longest runs in
   * real text measured: Hebrew with vowels and cantillation 5, the Qur'an with full marks 4, the
   * Rigveda with accents 3, Vietnamese (decomposed) 2, Thai 2; Tibetan stacks and Vedic marks are
   * derived from their orthographies (docs/DEEP_LINK_PROMPTS.md). 8 leaves room above all of them;
   * the Unicode stream-safe limit of 30 is the upper bound and is far too many to draw legibly.
   */
  const val MAX_MARKS = 8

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
    TOO_MANY_REMOVED("too many invisible formatting characters with no effect"),
    TOO_MANY_MARKS("more than $MAX_MARKS combining marks stacked on one character (they draw over the text around them)"),
    MARK_ON_SPACE("combining marks on white space (a mark needs a visible base)"),
    TOO_MUCH_WHITE_SPACE("too much white space other than ordinary spaces"),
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
    data class Approvable(
      override val query: String,
      val joiningCount: Int = 0,
      /** Invisible characters with no effect that were removed before the prompt was shown. */
      val removedCount: Int = 0,
    ) : Review {
      val length: Int
        get() = query.length

      /** Number of lines of [query] (a prompt without a line break has one). */
      val lineCount: Int
        get() = lineCount(query)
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
    return when (UCharacter.getType(cp)) {
      UCharacterCategory.FORMAT.toInt() -> Reason.FORMAT_CHARACTER
      UCharacterCategory.PRIVATE_USE.toInt() -> Reason.PRIVATE_USE
      UCharacterCategory.UNASSIGNED.toInt() -> Reason.UNASSIGNED
      UCharacterCategory.SURROGATE.toInt() -> Reason.UNPAIRED_SURROGATE
      UCharacterCategory.CONTROL.toInt() -> Reason.CONTROL_CHARACTER
      UCharacterCategory.LINE_SEPARATOR.toInt(),
      UCharacterCategory.PARAGRAPH_SEPARATOR.toInt() -> Reason.LINE_SEPARATOR
      else -> null
    }
  }

  /** What was found in a prompt: why it cannot be shown as sent, and how many joining characters it holds. */
  class Inspection(val reasons: Set<Reason>, val joiningCount: Int)

  /** Looks at every code point of [text]; the reasons are empty when it is fully visible. */
  fun inspect(text: String): Inspection {
    val found = linkedSetOf<Reason>()
    var contextual = false
    var marks = 0
    var base = -1
    var prev = -1
    var i = 0
    while (i < text.length) {
      val cp = text.codePointAt(i)
      reasonFor(cp)?.let { found.add(it) }
      if (JoiningCharacters.isContextual(cp)) contextual = true
      // A run of marks is not broken by a joiner or a zero-width space: only a base ends it.
      if (isStackedMark(cp)) {
        if (++marks > MAX_MARKS) found.add(Reason.TOO_MANY_MARKS)
        // A mark needs a visible base: none (start of the prompt), white space or a line break,
        // or only a joiner or zero-width space before it (a joiner does not make a base: the
        // base is the last code point before it), or a variation selector (except the keycap
        // U+20E3 after U+FE0F) in front of it draws on nothing that can be seen.
        if (isVariationSelector(cp)) {
          if (base >= 0 && isSpaceLike(base)) found.add(Reason.MARK_ON_SPACE)
        } else if (
          base < 0 || isSpaceLike(base) || (isVariationSelector(prev) && cp != 0x20E3)
        ) {
          found.add(Reason.MARK_ON_SPACE)
        }
      } else if (!JoiningCharacters.isInvisibleJoining(cp)) {
        marks = 0
        base = cp
      }
      prev = cp
      i += Character.charCount(cp)
    }
    if (!contextual) return Inspection(found, 0)
    val joining = JoiningCharacters.check(text)
    found.addAll(joining.reasons)
    return Inspection(found, joining.joiningCount)
  }

  /** Every reason the prompt cannot be shown as it is sent; empty when it is fully visible. */
  fun invisibleReasons(text: String): Set<Reason> = inspect(text).reasons

  private fun isVariationSelector(cp: Int): Boolean =
    cp in 0xFE00..0xFE0F || cp in 0x180B..0x180D || cp == 0x180F

  private fun isStackedMark(cp: Int): Boolean {
    val type = UCharacter.getType(cp)
    return type == UCharacterCategory.NON_SPACING_MARK.toInt() ||
      type == UCharacterCategory.ENCLOSING_MARK.toInt()
  }

  /**
   * True for every code point that is white space by Unicode: the White_Space property (which holds
   * U+0009 to U+000D, U+0020, U+0085, U+00A0, U+1680, U+2000 to U+200A, U+2028, U+2029, U+202F,
   * U+205F and U+3000) or any space, line or paragraph separator category.
   */
  fun isSpaceLike(cp: Int): Boolean {
    if (UCharacter.hasBinaryProperty(cp, UProperty.WHITE_SPACE)) return true
    val type = UCharacter.getType(cp)
    return type == UCharacterCategory.SPACE_SEPARATOR.toInt() ||
      type == UCharacterCategory.LINE_SEPARATOR.toInt() ||
      type == UCharacterCategory.PARAGRAPH_SEPARATOR.toInt()
  }

  /**
   * White space that a prompt may hold and that is collapsed: spaces, tabs and the space separators
   * (no-break, ideographic, en, em, narrow no-break and the rest). A line break (newline) is not one
   * of them, and neither are the line-break controls that are refused (reasonFor).
   */
  private fun isCollapsibleSpace(cp: Int): Boolean =
    cp != '\n'.code && isSpaceLike(cp) && reasonFor(cp) == null

  /**
   * Number of lines in [text]: one more than its line feeds. Lines that are long wrap into more
   * on screen, and how many depends on the screen, so the dialog states characters first and does
   * not claim more than this.
   */
  fun lineCount(text: String): Int = 1 + text.count { it == '\n' }

  /**
   * Collapses every run of two or more blank lines to one empty line, and every run of more than
   * [MAX_SPACE_RUN] white-space characters inside a line to one ordinary space. A line is blank when
   * every code point in it is a collapsible white-space character, so lines of no-break spaces,
   * ideographic spaces and the other Unicode spaces count as blank, not only spaces and tabs. A
   * single narrow no-break space, as in French or Mongolian typography, is a run of one and stays.
   * Linear in the length of the text (no regular expression, so no stack overflow on a long run).
   */
  fun collapseBlankLines(text: String): String {
    val lines = text.split('\n').map { collapseSpaceRuns(it) }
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

  /**
   * Collapses white-space runs inside one line, in two steps. (1) A run of more than one non-ASCII
   * space character becomes one ordinary space; a single one stays (a narrow no-break space before a
   * French colon), and so do two ideographic spaces at the very start of the line (the Chinese
   * paragraph indent). (2) A run of more than [MAX_SPACE_RUN] collapsible white-space characters,
   * ASCII or not, becomes one ordinary space. Linear in the length of the line.
   */
  private fun collapseSpaceRuns(line: String): String {
    var needed = false
    var run = 0
    var k = 0
    while (k < line.length) {
      val cp = line.codePointAt(k)
      run = if (isCollapsibleSpace(cp)) run + 1 else 0
      if (run > MAX_SPACE_RUN || (run > 1 && cp > 0x7F)) {
        needed = true
        break
      }
      k += Character.charCount(cp)
    }
    if (!needed) return line
    val points = line.codePoints().toArray()
    // Step 1: runs of non-ASCII spaces.
    val first = StringBuilder(line.length)
    var i = 0
    while (i < points.size) {
      if (isNonAsciiSpace(points[i])) {
        var j = i
        while (j < points.size && isNonAsciiSpace(points[j])) j++
        val indent = i == 0 && j == 2 && points[0] == IDEOGRAPHIC_SPACE && points[1] == IDEOGRAPHIC_SPACE
        if (j - i == 1 || indent) {
          for (m in i until j) first.appendCodePoint(points[m])
        } else {
          first.append(' ')
        }
        i = j
      } else {
        first.appendCodePoint(points[i])
        i++
      }
    }
    // Step 2: any run of more than MAX_SPACE_RUN collapsible white-space characters.
    val text = first.toString()
    val sb = StringBuilder(text.length)
    var runStart = -1
    var runLength = 0
    var n = 0
    while (n < text.length) {
      val cp = text.codePointAt(n)
      val width = Character.charCount(cp)
      if (isCollapsibleSpace(cp)) {
        if (runStart < 0) runStart = n
        runLength++
      } else {
        flushRun(sb, text, runStart, n, runLength)
        runStart = -1
        runLength = 0
        sb.appendCodePoint(cp)
      }
      n += width
    }
    flushRun(sb, text, runStart, text.length, runLength)
    return sb.toString()
  }

  private fun isNonAsciiSpace(cp: Int): Boolean = cp > 0x7F && isCollapsibleSpace(cp)

  private fun flushRun(sb: StringBuilder, line: String, start: Int, end: Int, length: Int) {
    if (start < 0) return
    if (length > MAX_SPACE_RUN) sb.append(' ') else sb.append(line, start, end)
  }

  /**
   * True when white space other than single ASCII spaces and line breaks (a tab, a run of two or more
   * ASCII spaces, or any non-ASCII space) is more than a quarter of the code points of [text] and
   * [text] is longer than [WHITE_SPACE_MIN_LENGTH]. Such text is mostly padding.
   */
  private fun tooMuchWhiteSpace(text: String): Boolean {
    var total = 0
    var unusual = 0
    var asciiRun = 0
    var i = 0
    fun endRun() {
      if (asciiRun > 1) unusual += asciiRun
      asciiRun = 0
    }
    while (i < text.length) {
      val cp = text.codePointAt(i)
      total++
      if (cp == ' '.code) {
        asciiRun++
      } else {
        endRun()
        if (cp != '\n'.code && isSpaceLike(cp)) unusual++
      }
      i += Character.charCount(cp)
    }
    endRun()
    return total > WHITE_SPACE_MIN_LENGTH && unusual * 4 > total
  }

  /** True when the text holds nothing but line feeds and collapsible white space. */
  private fun String.isBlankText(): Boolean = split('\n').all { it.isBlankLine() }

  private fun String.isBlankLine(): Boolean {
    var i = 0
    while (i < length) {
      val cp = codePointAt(i)
      if (!isCollapsibleSpace(cp)) return false
      i += Character.charCount(cp)
    }
    return true
  }

  /** More than [JoiningCharacters.MAX_REMOVED] removed, or more than one per four visible characters (first four free). */
  private fun tooManyRemoved(removed: Int, text: String): Boolean {
    if (removed == 0) return false
    if (removed > JoiningCharacters.MAX_REMOVED) return true
    var visible = 0
    var i = 0
    while (i < text.length) {
      val cp = text.codePointAt(i)
      if (!isSpaceLike(cp)) visible++
      i += Character.charCount(cp)
    }
    return removed > JoiningCharacters.SCRIPT_JOINER_FREE &&
      removed * JoiningCharacters.SCRIPT_JOINER_RATIO > visible
  }

  fun review(query: String?): Review? {
    if (query.isNullOrEmpty()) return null
    // Collapsing only removes blank lines and long runs of white space, never a character that
    // could be refused (refused line-break controls are not collapsible), and a joining character
    // never sits beside white space, so the collapsed text is the one that is inspected: what is
    // analysed, counted, shown and sent are the same string.
    val cleaned = JoiningCharacters.clean(query)
    val collapsed = collapseBlankLines(cleaned.text)
    val inspection = inspect(collapsed)
    val reasons = inspection.reasons.toMutableSet()
    if (tooManyRemoved(cleaned.removed, collapsed)) reasons.add(Reason.TOO_MANY_REMOVED)
    if (tooMuchWhiteSpace(collapsed)) reasons.add(Reason.TOO_MUCH_WHITE_SPACE)
    if (reasons.isNotEmpty()) return Review.Refused(query, reasons)
    return when {
      collapsed.isBlankText() -> null
      collapsed.length > MAX_LENGTH -> Review.TooLong(collapsed)
      else -> Review.Approvable(collapsed, inspection.joiningCount, cleaned.removed)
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
