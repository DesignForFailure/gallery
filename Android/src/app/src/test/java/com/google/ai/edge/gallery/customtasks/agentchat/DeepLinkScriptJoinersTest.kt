// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.customtasks.agentchat

import com.google.ai.edge.gallery.customtasks.agentchat.DeepLinkPrompt.Reason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ZWNJ between Arabic-script letters (Persian, Urdu) and the zero-width space between letters of
 * Khmer, Thai, Lao and Burmese. Robolectric at SDK 31 (Android 12's android.icu).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class DeepLinkScriptJoinersTest {
  private val zwnj = "\u200C"
  private val zwsp = "\u200B"
  private val zwj = "\u200D"

  private fun assertAccepted(query: String, joining: Int) {
    val review = DeepLinkPrompt.review(query)
    assertTrue("expected approvable: ${query.map { it.code.toString(16) }}", review is DeepLinkPrompt.Review.Approvable)
    review as DeepLinkPrompt.Review.Approvable
    assertEquals(query, review.query)
    assertEquals(joining, review.joiningCount)
    assertEquals(query, DeepLinkPrompt.textToSend(query, approvedQuery = query))
  }

  private fun assertRefused(query: String, reason: Reason) {
    val review = DeepLinkPrompt.review(query)
    assertTrue("expected refusal: ${query.take(40).map { it.code.toString(16) }}", review is DeepLinkPrompt.Review.Refused)
    assertTrue("reasons ${(review as DeepLinkPrompt.Review.Refused).reasons}", review.reasons.contains(reason))
    assertNull(DeepLinkPrompt.textToSend(query, approvedQuery = query))
  }

  // ---- Persian and Urdu ZWNJ ----

  private val karHa = "\u06A9\u0627\u0631${zwnj}\u0647\u0627" // kar-ZWNJ-ha: after reh (right-joining)
  private val sedaHa = "\u0635\u062F\u0627${zwnj}\u0647\u0627" // after alef
  private val beShumar = "\u0628\u06D2${zwnj}\u0634\u0645\u0627\u0631" // Urdu: after yeh barree
  private val existing = "\u0645\u06CC${zwnj}\u062E\u0648\u0627\u0647\u0645" // mi-ZWNJ-khaham (already accepted)

  @Test
  fun zwnjAfterNonJoiningArabicScriptLettersIsAccepted() {
    assertAccepted(karHa, 1)
    assertAccepted(sedaHa, 1)
    assertAccepted(beShumar, 1)
    assertAccepted(existing, 1)
    assertAccepted("$karHa $sedaHa $beShumar", 3)
    // transparent marks between the letters and the ZWNJ
    assertAccepted("\u0631\u064E${zwnj}\u064E\u0647", 1)
  }

  @Test
  fun zwnjBesideDigitsLatinWhiteSpacePunctuationOrAtAnEndIsStillRefused() {
    val beh = "\u0628"
    assertRefused("\u06F1$zwnj$beh", Reason.JOINER_CONTEXT) // Persian digit before
    assertRefused("$beh$zwnj\u06F1", Reason.JOINER_CONTEXT)
    assertRefused("1$zwnj$beh", Reason.JOINER_CONTEXT)
    assertRefused("a$zwnj$beh", Reason.JOINER_CONTEXT) // Latin
    assertRefused("$beh${zwnj}a", Reason.JOINER_CONTEXT)
    assertRefused("\u0627 $zwnj$beh", Reason.JOINER_CONTEXT) // white space
    assertRefused("\u0627$zwnj $beh", Reason.JOINER_CONTEXT)
    assertRefused("\u0627\n$zwnj$beh", Reason.JOINER_CONTEXT)
    assertRefused("\u0627\u060C$zwnj$beh", Reason.JOINER_CONTEXT) // Arabic comma
    assertRefused("\u0627$zwnj\u061F$beh", Reason.JOINER_CONTEXT) // Arabic question mark
    assertRefused("$zwnj\u0627$beh", Reason.JOINER_CONTEXT) // start
    assertRefused("\u0627$beh$zwnj", Reason.JOINER_CONTEXT) // end
    assertRefused("\u0627$zwnj$zwnj$beh", Reason.JOINER_CONTEXT) // doubled
    assertRefused("\u0627$zwnj$zwj$beh", Reason.JOINER_CONTEXT)
    assertRefused("\u05D0$zwnj\u05D1", Reason.JOINER_CONTEXT) // Hebrew is not Arabic script
    assertRefused("\u0627$zwnj\u0301\u0301\u0301\u0301\u0301\u0301\u0301\u0301\u0301a", Reason.JOINER_CONTEXT)
  }

  @Test
  fun arabicZwnjIsCountedAndCappedLikeEveryOtherJoiner() {
    val unit = "\u0627${zwnj}\u0628\u0628\u0628\u0628" // 5 visible characters per ZWNJ
    // 1 in 4: five visible characters per ZWNJ passes, up to 256 joining characters in all
    assertAccepted(unit.repeat(256), 256)
    assertRefused(unit.repeat(257), Reason.TOO_MANY_JOINERS)
    // too dense: every other character a ZWNJ
    assertRefused(("\u0627$zwnj").repeat(100) + "\u0628", Reason.TOO_MANY_JOINERS)
    assertRefused(("\u0627${zwnj}\u0628").repeat(100), Reason.TOO_MANY_JOINERS)
    // the dialog count includes them
    val review = DeepLinkPrompt.review("$karHa $sedaHa") as DeepLinkPrompt.Review.Approvable
    assertEquals(2, review.joiningCount)
  }

  // ---- zero-width space in Khmer, Thai, Lao and Burmese ----

  private val khmer = "\u1781\u17D2\u1789\u17BB\u17C6${zwsp}\u1785\u1784\u17CB${zwsp}\u1791\u17C5${zwsp}\u1795\u17D2\u1791\u17C7"
  private val burmese = "\u1019\u103C\u1014\u103A\u1019\u102C${zwsp}\u1005\u102C"
  private val thai = "\u0E09\u0E31\u0E19${zwsp}\u0E44\u0E1B"
  private val lao = "\u0EAA\u0EB0\u0E9A\u0EB2${zwsp}\u0E8D\u0E94\u0EB5"

  @Test
  fun zwspBetweenLettersOfOneScriptIsAcceptedAndCounted() {
    assertAccepted(khmer, 3)
    assertAccepted(burmese, 1)
    assertAccepted(thai, 1)
    assertAccepted(lao, 1)
    assertAccepted("$khmer\n$thai", 4)
    // between a letter and a mark of the same script
    assertAccepted("\u1781${zwsp}\u17BB", 1)
  }

  @Test
  fun zwspAnywhereElseIsRefused() {
    val k1 = "\u1781"
    val k2 = "\u1782"
    assertRefused("a${zwsp}b", Reason.FORMAT_CHARACTER)
    assertRefused("$k1${zwsp}b", Reason.FORMAT_CHARACTER) // Khmer then Latin
    assertRefused("a$zwsp$k1", Reason.FORMAT_CHARACTER)
    assertRefused("$k1$zwsp\u0E01", Reason.FORMAT_CHARACTER) // Khmer then Thai
    assertRefused("\u0E01$zwsp\u0E81", Reason.FORMAT_CHARACTER) // Thai then Lao
    assertRefused("$k1$zwsp\u17E1", Reason.FORMAT_CHARACTER) // Khmer digit after
    assertRefused("\u17E1$zwsp$k1", Reason.FORMAT_CHARACTER)
    assertRefused("$k1 $zwsp$k2", Reason.FORMAT_CHARACTER) // white space
    assertRefused("$k1$zwsp $k2", Reason.FORMAT_CHARACTER)
    assertRefused("$k1\n$zwsp$k2", Reason.FORMAT_CHARACTER)
    assertRefused("$zwsp$k1$k2", Reason.FORMAT_CHARACTER) // start
    assertRefused("$k1$k2$zwsp", Reason.FORMAT_CHARACTER) // end
    assertRefused("$k1$zwsp$zwsp$k2", Reason.FORMAT_CHARACTER) // doubled
    assertRefused("$k1$zwsp$zwnj$k2", Reason.FORMAT_CHARACTER)
    assertRefused("$k1$zwj$zwsp$k2", Reason.FORMAT_CHARACTER)
    assertRefused("\u4E2D$zwsp\u6587", Reason.FORMAT_CHARACTER) // CJK, Hebrew, Arabic, Devanagari
    assertRefused("\u05D0$zwsp\u05D1", Reason.FORMAT_CHARACTER)
    assertRefused("\u0628$zwsp\u0628", Reason.FORMAT_CHARACTER)
    assertRefused("\u0915$zwsp\u0916", Reason.FORMAT_CHARACTER)
  }

  @Test
  fun zwspIsCappedLikeEveryOtherJoiner() {
    val dense = ("\u1781$zwsp").repeat(100) + "\u1781" // a ZWSP after every letter
    assertRefused(dense, Reason.TOO_MANY_JOINERS)
    val word = "\u1781\u1782\u1783\u1784\u1785" // five letters per ZWSP: 1 in 5
    assertAccepted((word + zwsp).repeat(256) + word, 256)
    assertRefused((word + zwsp).repeat(257) + word, Reason.TOO_MANY_JOINERS)
  }
}
