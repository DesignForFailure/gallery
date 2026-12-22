// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.customtasks.agentchat

import android.icu.lang.UCharacter
import android.icu.lang.UCharacterCategory
import android.icu.lang.UProperty
import android.icu.lang.UScript

/**
 * Decides which joining characters a deep-link prompt may contain. Joining characters (zero width
 * joiner U+200D, zero width non-joiner U+200C, emoji and text variation selectors, and the tag
 * characters of subdivision flags) draw nothing of their own, so a prompt may hold one only where it
 * has a job to do and a visible character on each side of it. Everything is decided on the code
 * points of the exact text that is shown and sent.
 *
 * Rules (the reasons are recorded in docs/DEEP_LINK_PROMPTS.md):
 * - ZWJ: between two emoji elements, at most [MAX_EMOJI_ELEMENTS] elements in a chain. An element is an
 *   Extended_Pictographic emoji that has emoji presentation by default (Emoji_Presentation), or that
 *   has a variation sequence ([EmojiVariationBases]) and is followed by an explicit U+FE0F, or that is
 *   an Emoji_Modifier_Base followed by an emoji modifier. A text-presentation symbol without U+FE0F is
 *   not an element. Or directly after a virama
 *   (canonical combining class 9, RFC 5892 appendix A.2); or between a letter and a virama
 *   (Bengali ra, ZWJ, virama, ya; an extension of A.2).
 * - ZWNJ: directly after a virama, or between joining letters as in RFC 5892 appendix A.1
 *   (Joining_Type L or D, any T, ZWNJ, any T, R or D). The broader UAX #31 form (any letter of one
 *   script before any letter of the same script) is not used: it would allow a ZWNJ between Latin
 *   letters, which is exactly the hiding case.
 * - Cleaning ([clean], run once before analysis): a character with no visible effect never reaches
 *   the agent. A ZWNJ between two Arabic-script letters (transparent marks aside) where A.1 does not
 *   hold (the letter before does not join forward: Persian kar-ZWNJ-ha, Urdu be-ZWNJ-shumar) changes
 *   nothing on screen and is removed. A ZWSP (U+200B) between two letters of the same one of Khmer,
 *   Thai, Lao or Burmese (Myanmar), or after a mark of that script and before a letter of it, is only
 *   a line-break hint and is removed. If removing would join marks to a different base (a mark right
 *   after the ZWNJ or the ZWSP) it is left in place and refused. Removed characters are not counted
 *   toward the caps; more than [MAX_REMOVED] of them, or more than one per [SCRIPT_JOINER_RATIO] of
 *   the other visible characters (the first [SCRIPT_JOINER_FREE] are free), is refused.
 * - U+FE0E and U+FE0F: directly after a code point that has an emoji and text variation sequence in
 *   [EmojiVariationBases] (Unicode's emoji-variation-sequences.txt; ICU has no property for this set,
 *   and the broad Emoji property is not used because it holds the digits, "#" and "*"). For the digits,
 *   "#" and "*" only U+FE0F, and only when U+20E3 (combining enclosing keycap) follows immediately;
 *   U+FE0E is refused there. A selector after a selector, a letter or an emoji modifier is refused.
 *   What follows a selector must be nothing, white space, a ZWJ (checked on its own) or a visible
 *   character that is not itself a joining character. Other variation selectors are refused.
 * - Tag characters: only the three subdivision flags that Unicode recommends for general
 *   interchange (England, Scotland, Wales), spelled U+1F3F4, five tags, U+E007F.
 * - A ZWJ or ZWNJ needs a visible character that is not white space and not another joining
 *   character on both sides: none at the start or end, beside white space, or two in a row. A
 *   selector has its base before it; after it, the end of the prompt or of the emoji (white space) is
 *   enough.
 * - Caps: [MAX_JOINING] joining characters in all, [MAX_FLAGS] flags, and zero width joiners and
 *   non-joiners outside emoji at most one in [SCRIPT_JOINER_RATIO] of the other visible characters
 *   (the first [SCRIPT_JOINER_FREE] are always allowed).
 *
 * Unicode data comes from android.icu (API 24; EXTENDED_PICTOGRAPHIC from API 29, the emoji
 * properties from API 28, all available at the minimum SDK 31, which carries Unicode 13) and, for the
 * variation sequences, from [EmojiVariationBases] (Unicode 13.0). Characters newer than the device's data are
 * unassigned there and refused. Not covered: see the documentation file.
 */
internal object JoiningCharacters {
  const val ZWNJ = 0x200C
  const val ZWJ = 0x200D
  const val VS_TEXT = 0xFE0E
  const val VS_EMOJI = 0xFE0F
  const val BLACK_FLAG = 0x1F3F4
  const val TAG_CANCEL = 0xE007F
  const val ZWSP = 0x200B
  /** Most characters [clean] may remove from one prompt. */
  const val MAX_REMOVED = 256

  /** Joining characters in one prompt, tags of flags included. */
  const val MAX_JOINING = 256
  const val MAX_FLAGS = 16
  /** Emoji elements in one ZWJ chain (the longest recommended sequences have four). */
  const val MAX_EMOJI_ELEMENTS = 5
  /** ZWNJ and script ZWJ may be at most 1/[SCRIPT_JOINER_RATIO] of the other visible characters. */
  const val SCRIPT_JOINER_RATIO = 4
  /** A short prompt may have this many of them whatever the ratio (a single conjunct, a short word). */
  const val SCRIPT_JOINER_FREE = 4
  /** Transparent marks skipped on either side of a ZWNJ when looking for joining letters. */
  const val MAX_TRANSPARENT = DeepLinkPrompt.MAX_MARKS
  private const val VIRAMA = 9

  private val FLAG_SPELLINGS = listOf("gbeng", "gbsct", "gbwls")

  class Result(val reasons: Set<DeepLinkPrompt.Reason>, val joiningCount: Int)

  /** Scripts whose word-break hint is the zero-width space. */
  private val ZWSP_SCRIPTS = setOf(UScript.KHMER, UScript.THAI, UScript.LAO, UScript.MYANMAR)

  fun isContextual(cp: Int): Boolean =
    cp == ZWJ || cp == ZWNJ || isVariationSelector(cp) || cp in 0xE0000..0xE007F

  /** The characters that draw nothing and are checked here: they do not end a run of marks. */
  fun isInvisibleJoining(cp: Int): Boolean = cp == ZWJ || cp == ZWNJ || cp == ZWSP

  private fun isVariationSelector(cp: Int) =
    cp in 0xFE00..0xFE0F || cp in 0x180B..0x180D || cp == 0x180F

  private fun isJoiner(cp: Int) = isInvisibleJoining(cp)

  private fun isEmojiBase(cp: Int) =
    Character.isValidCodePoint(cp) &&
      UCharacter.hasBinaryProperty(cp, UProperty.EXTENDED_PICTOGRAPHIC) &&
      UCharacter.hasBinaryProperty(cp, UProperty.EMOJI) &&
      !UCharacter.hasBinaryProperty(cp, UProperty.EMOJI_MODIFIER)

  private fun isEmojiModifier(cp: Int) = UCharacter.hasBinaryProperty(cp, UProperty.EMOJI_MODIFIER)

  /** The digits, "#" and "*": they have variation sequences, but only the keycap one may be used. */
  private fun isKeycapBase(cp: Int) = cp == '#'.code || cp == '*'.code || cp in '0'.code..'9'.code

  private const val KEYCAP = 0x20E3

  private fun isVirama(cp: Int) = UCharacter.getCombiningClass(cp) == VIRAMA

  private fun joiningType(cp: Int) = UCharacter.getIntPropertyValue(cp, UProperty.JOINING_TYPE)

  private fun isSpace(cp: Int) = DeepLinkPrompt.isSpaceLike(cp)

  /** True when [cp] exists and is a visible character that is not white space or a joiner. */
  private fun isVisible(c: IntArray, i: Int) =
    i in c.indices && !isSpace(c[i]) && !isJoiner(c[i])

  /**
   * End (exclusive) of the emoji element that starts at [s], or -1 when there is none. An element
   * is a base with emoji presentation: by default (Emoji_Presentation), through an explicit U+FE0F
   * (only where the base has a variation sequence), or through an emoji modifier.
   */
  private fun elementEnd(c: IntArray, s: Int): Int {
    if (s !in c.indices || !isEmojiBase(c[s])) return -1
    val next = c.getOrNull(s + 1)
    return when {
      next == VS_EMOJI && EmojiVariationBases.contains(c[s]) -> s + 2
      next != null && isEmojiModifier(next) &&
        UCharacter.hasBinaryProperty(c[s], UProperty.EMOJI_MODIFIER_BASE) -> s + 2
      UCharacter.hasBinaryProperty(c[s], UProperty.EMOJI_PRESENTATION) -> s + 1
      else -> -1
    }
  }

  /** Start index of the emoji element that ends just before [end], or -1 when there is none. */
  private fun elementStart(c: IntArray, end: Int): Int {
    for (s in intArrayOf(end - 1, end - 2)) {
      if (s >= 0 && elementEnd(c, s) == end) return s
    }
    return -1
  }

  private fun zwjBetweenEmoji(c: IntArray, i: Int): Boolean {
    val start = elementStart(c, i)
    if (start < 0 || elementEnd(c, i + 1) < 0) return false
    // Count the elements of the chain this ZWJ belongs to, the following one included.
    var elements = 2
    var s = start
    while (s >= 2 && c[s - 1] == ZWJ && elements <= MAX_EMOJI_ELEMENTS) {
      s = elementStart(c, s - 1)
      if (s < 0) break
      elements++
    }
    return elements <= MAX_EMOJI_ELEMENTS
  }

  /** True when the selector at [i] (U+FE0E or U+FE0F) stands where the rules allow it. */
  private fun selectorAllowed(c: IntArray, i: Int): Boolean {
    if (i == 0) return false
    val base = c[i - 1]
    val baseOk =
      if (isKeycapBase(base)) c[i] == VS_EMOJI && c.getOrNull(i + 1) == KEYCAP
      else EmojiVariationBases.contains(base)
    if (!baseOk) return false
    val next = c.getOrNull(i + 1) ?: return true
    return isSpace(next) || next == ZWJ || (isVisible(c, i + 1) && !isContextual(next))
  }

  private fun zwjAfterOrBeforeVirama(c: IntArray, i: Int): Boolean =
    (i > 0 && isVirama(c[i - 1])) ||
      (i > 0 && UCharacter.isLetter(c[i - 1]) && i + 1 < c.size && isVirama(c[i + 1]))

  private fun isArabicLetter(cp: Int) =
    UCharacter.isLetter(cp) && UScript.getScript(cp) == UScript.ARABIC

  private fun isLetterOrMark(cp: Int): Boolean {
    if (UCharacter.isLetter(cp)) return true
    val type = UCharacter.getType(cp)
    return type == UCharacterCategory.NON_SPACING_MARK.toInt() ||
      type == UCharacterCategory.COMBINING_SPACING_MARK.toInt() ||
      type == UCharacterCategory.ENCLOSING_MARK.toInt()
  }

  /** The ZWNJ at [i] sits between joining letters (RFC 5892 A.1), transparent marks aside. */
  private fun zwnjJoinsLetters(c: IntArray, i: Int): Boolean {
    val b = skipTransparentBack(c, i)
    val a = skipTransparentForward(c, i)
    if (b < 0 || a >= c.size) return false
    val before = joiningType(c[b])
    val after = joiningType(c[a])
    return (before == UCharacter.JoiningType.LEFT_JOINING || before == UCharacter.JoiningType.DUAL_JOINING) &&
      (after == UCharacter.JoiningType.RIGHT_JOINING || after == UCharacter.JoiningType.DUAL_JOINING)
  }

  /** Index of the first non-transparent code point before [i] (within [MAX_TRANSPARENT]), or -1. */
  private fun skipTransparentBack(c: IntArray, i: Int): Int {
    var b = i - 1
    var skipped = 0
    while (b >= 0 && joiningType(c[b]) == UCharacter.JoiningType.TRANSPARENT && skipped < MAX_TRANSPARENT) {
      b--
      skipped++
    }
    return if (b >= 0 && joiningType(c[b]) != UCharacter.JoiningType.TRANSPARENT) b else -1
  }

  /** Index of the first non-transparent code point after [i] (within [MAX_TRANSPARENT]), or c.size. */
  private fun skipTransparentForward(c: IntArray, i: Int): Int {
    var a = i + 1
    var skipped = 0
    while (a < c.size && joiningType(c[a]) == UCharacter.JoiningType.TRANSPARENT && skipped < MAX_TRANSPARENT) {
      a++
      skipped++
    }
    return if (a < c.size && joiningType(c[a]) == UCharacter.JoiningType.TRANSPARENT) c.size else a
  }

  /** The ZWNJ at [i] has no visible effect and may go: Arabic letters on both sides, A.1 not met, nothing but letters touching it after. */
  private fun zwnjWithoutEffect(c: IntArray, i: Int): Boolean {
    if (i == 0 || i + 1 >= c.size) return false
    // A mark right after it would change base if the ZWNJ went.
    if (joiningType(c[i + 1]) == UCharacter.JoiningType.TRANSPARENT) return false
    val b = skipTransparentBack(c, i)
    if (b < 0 || !isArabicLetter(c[b]) || !isArabicLetter(c[i + 1])) return false
    return !zwnjJoinsLetters(c, i)
  }

  /** The ZWSP at [i] only hints a line break: a letter (or mark) of one of [ZWSP_SCRIPTS] before, a letter of the same script after. */
  private fun zwspWithoutEffect(c: IntArray, i: Int): Boolean {
    if (i == 0 || i + 1 >= c.size) return false
    val script = UScript.getScript(c[i - 1])
    return script in ZWSP_SCRIPTS &&
      isLetterOrMark(c[i - 1]) &&
      UCharacter.isLetter(c[i + 1]) &&
      UScript.getScript(c[i + 1]) == script
  }

  /** [text] without the ZWNJ and ZWSP characters that have no visible effect, and how many went. */
  class Cleaned(val text: String, val removed: Int)

  fun clean(text: String): Cleaned {
    if (text.indexOf(ZWNJ.toChar()) < 0 && text.indexOf(ZWSP.toChar()) < 0) return Cleaned(text, 0)
    val c = text.codePoints().toArray()
    val sb = StringBuilder(text.length)
    var removed = 0
    for (i in c.indices) {
      val drop = (c[i] == ZWNJ && zwnjWithoutEffect(c, i)) || (c[i] == ZWSP && zwspWithoutEffect(c, i))
      if (drop) removed++ else sb.appendCodePoint(c[i])
    }
    return Cleaned(sb.toString(), removed)
  }

  /** Length of the whitelisted flag sequence starting at [i] (7), or 0. */
  private fun flagLength(c: IntArray, i: Int): Int {
    if (c[i] != BLACK_FLAG || i + 6 >= c.size || c[i + 6] != TAG_CANCEL) return 0
    if (!(i + 1..i + 5).all { c[it] in 0xE0061..0xE007A }) return 0
    val spelled = String(CharArray(5) { (c[i + 1 + it] - 0xE0000).toChar() })
    return if (spelled in FLAG_SPELLINGS) 7 else 0
  }

  /** Checks every joining character in [text]; [Result.reasons] is empty when all are allowed. */
  fun check(text: String): Result {
    val c = text.codePoints().toArray()
    val reasons = linkedSetOf<DeepLinkPrompt.Reason>()
    var joining = 0
    var scriptJoiners = 0
    var flags = 0
    var other = 0
    var i = 0
    while (i < c.size) {
      val cp = c[i]
      when {
        cp == BLACK_FLAG && flagLength(c, i) == 7 -> {
          flags++
          joining += 6
          other++
          i += 7
          continue
        }
        cp in 0xE0000..0xE007F -> {
          reasons.add(DeepLinkPrompt.Reason.TAG_CHARACTER)
          joining++
        }
        cp == VS_EMOJI || cp == VS_TEXT -> {
          joining++
          if (!selectorAllowed(c, i)) reasons.add(DeepLinkPrompt.Reason.VARIATION_SELECTOR)
        }
        isVariationSelector(cp) -> {
          joining++
          reasons.add(DeepLinkPrompt.Reason.VARIATION_SELECTOR)
        }
        cp == ZWJ -> {
          joining++
          val emoji = isVisible(c, i + 1) && zwjBetweenEmoji(c, i)
          val script = isVisible(c, i + 1) && isVisible(c, i - 1) && zwjAfterOrBeforeVirama(c, i)
          if (!emoji && !script) reasons.add(DeepLinkPrompt.Reason.JOINER_CONTEXT)
          if (!emoji) scriptJoiners++
        }
        cp == ZWNJ -> {
          joining++
          scriptJoiners++
          val afterVirama = i > 0 && isVirama(c[i - 1]) && isVisible(c, i + 1)
          if (!afterVirama && !zwnjJoinsLetters(c, i)) reasons.add(DeepLinkPrompt.Reason.JOINER_CONTEXT)
        }
        !isSpace(cp) -> other++
      }
      i++
    }
    if (joining > MAX_JOINING || flags > MAX_FLAGS || (scriptJoiners > SCRIPT_JOINER_FREE && scriptJoiners * SCRIPT_JOINER_RATIO > other)) {
      reasons.add(DeepLinkPrompt.Reason.TOO_MANY_JOINERS)
    }
    return Result(reasons, joining)
  }
}
