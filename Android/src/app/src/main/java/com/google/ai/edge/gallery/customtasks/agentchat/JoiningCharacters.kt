// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.customtasks.agentchat

import android.icu.lang.UCharacter
import android.icu.lang.UProperty

/**
 * Decides which joining characters a deep-link prompt may contain. Joining characters (zero width
 * joiner U+200D, zero width non-joiner U+200C, emoji and text variation selectors, and the tag
 * characters of subdivision flags) draw nothing of their own, so a prompt may hold one only where it
 * has a job to do and a visible character on each side of it. Everything is decided on the code
 * points of the exact text that is shown and sent.
 *
 * Rules (the reasons are recorded in docs/DEEP_LINK_PROMPTS.md):
 * - ZWJ: between two emoji elements (UTS #51: an Extended_Pictographic emoji with an optional emoji
 *   modifier or U+FE0F), at most [MAX_EMOJI_ELEMENTS] elements in a chain; or directly after a virama
 *   (canonical combining class 9, RFC 5892 appendix A.2); or between a letter and a virama
 *   (Bengali ra, ZWJ, virama, ya; an extension of A.2).
 * - ZWNJ: directly after a virama, or between joining letters as in RFC 5892 appendix A.1
 *   (Joining_Type L or D, any T, ZWNJ, any T, R or D). The broader UAX #31 form (any letter of one
 *   script before any letter of the same script) is not used: it would allow a ZWNJ between Latin
 *   letters, which is exactly the hiding case.
 * - U+FE0E and U+FE0F: directly after a code point with the Emoji property. Other variation
 *   selectors are refused.
 * - Tag characters: only the three subdivision flags that Unicode recommends for general
 *   interchange (England, Scotland, Wales), spelled U+1F3F4, five tags, U+E007F.
 * - A joining character needs a visible character that is not white space and not another joining
 *   character on both sides: none at the start or end, beside white space, or two in a row.
 * - Caps: [MAX_JOINING] joining characters in all, [MAX_FLAGS] flags, and zero width joiners and
 *   non-joiners outside emoji at most one in [SCRIPT_JOINER_RATIO] of the other visible characters
 *   (the first [SCRIPT_JOINER_FREE] are always allowed).
 *
 * Unicode data comes from android.icu (API 24; EXTENDED_PICTOGRAPHIC from API 29, all available at
 * the minimum SDK 31, which carries Unicode 13). Characters newer than the device's data are
 * unassigned there and refused. Not covered: see the documentation file.
 */
internal object JoiningCharacters {
  const val ZWNJ = 0x200C
  const val ZWJ = 0x200D
  const val VS_TEXT = 0xFE0E
  const val VS_EMOJI = 0xFE0F
  const val BLACK_FLAG = 0x1F3F4
  const val TAG_CANCEL = 0xE007F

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
  const val MAX_TRANSPARENT = 8
  private const val VIRAMA = 9

  private val FLAG_SPELLINGS = listOf("gbeng", "gbsct", "gbwls")

  class Result(val reasons: Set<DeepLinkPrompt.Reason>, val joiningCount: Int)

  fun isContextual(cp: Int): Boolean =
    cp == ZWJ || cp == ZWNJ || isVariationSelector(cp) || cp in 0xE0000..0xE007F

  private fun isVariationSelector(cp: Int) =
    cp in 0xFE00..0xFE0F || cp in 0x180B..0x180D || cp == 0x180F

  private fun isJoiner(cp: Int) = cp == ZWJ || cp == ZWNJ

  private fun isEmojiBase(cp: Int) =
    Character.isValidCodePoint(cp) &&
      UCharacter.hasBinaryProperty(cp, UProperty.EXTENDED_PICTOGRAPHIC) &&
      UCharacter.hasBinaryProperty(cp, UProperty.EMOJI) &&
      !UCharacter.hasBinaryProperty(cp, UProperty.EMOJI_MODIFIER)

  private fun isEmojiModifier(cp: Int) = UCharacter.hasBinaryProperty(cp, UProperty.EMOJI_MODIFIER)

  private fun isVirama(cp: Int) = UCharacter.getCombiningClass(cp) == VIRAMA

  private fun joiningType(cp: Int) = UCharacter.getIntPropertyValue(cp, UProperty.JOINING_TYPE)

  private fun isSpace(cp: Int) = Character.isWhitespace(cp) || Character.isSpaceChar(cp)

  /** True when [cp] exists and is a visible character that is not white space or a joiner. */
  private fun isVisible(c: IntArray, i: Int) =
    i in c.indices && !isSpace(c[i]) && !isJoiner(c[i])

  /** Start index of the emoji element that ends at [end], or -1 when there is none. */
  private fun elementStart(c: IntArray, end: Int): Int {
    if (end < 0) return -1
    var i = end
    if (c[i] == VS_EMOJI) i--
    else if (isEmojiModifier(c[i])) {
      i--
      if (i < 0) return -1
      return if (isEmojiBase(c[i])) i else -1
    }
    if (i < 0) return -1
    return if (isEmojiBase(c[i])) i else -1
  }

  private fun zwjBetweenEmoji(c: IntArray, i: Int): Boolean {
    val start = elementStart(c, i - 1)
    if (start < 0 || i + 1 >= c.size || !isEmojiBase(c[i + 1])) return false
    // Count the elements of the chain this ZWJ belongs to, the following one included.
    var elements = 2
    var s = start
    while (s >= 2 && c[s - 1] == ZWJ && elements <= MAX_EMOJI_ELEMENTS) {
      s = elementStart(c, s - 2)
      if (s < 0) break
      elements++
    }
    return elements <= MAX_EMOJI_ELEMENTS
  }

  private fun zwjAfterOrBeforeVirama(c: IntArray, i: Int): Boolean =
    (i > 0 && isVirama(c[i - 1])) ||
      (i > 0 && Character.isLetter(c[i - 1]) && i + 1 < c.size && isVirama(c[i + 1]))

  private fun zwnjJoinsLetters(c: IntArray, i: Int): Boolean {
    var b = i - 1
    var skipped = 0
    while (b >= 0 && joiningType(c[b]) == UCharacter.JoiningType.TRANSPARENT && skipped < MAX_TRANSPARENT) {
      b--
      skipped++
    }
    if (b < 0) return false
    val before = joiningType(c[b])
    if (before != UCharacter.JoiningType.LEFT_JOINING && before != UCharacter.JoiningType.DUAL_JOINING) {
      return false
    }
    var a = i + 1
    skipped = 0
    while (a < c.size && joiningType(c[a]) == UCharacter.JoiningType.TRANSPARENT && skipped < MAX_TRANSPARENT) {
      a++
      skipped++
    }
    if (a >= c.size) return false
    val after = joiningType(c[a])
    return after == UCharacter.JoiningType.RIGHT_JOINING || after == UCharacter.JoiningType.DUAL_JOINING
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
          val onEmoji = i > 0 && UCharacter.hasBinaryProperty(c[i - 1], UProperty.EMOJI) && !isEmojiModifier(c[i - 1])
          if (!onEmoji) reasons.add(DeepLinkPrompt.Reason.VARIATION_SELECTOR)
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
