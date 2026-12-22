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
 * Khmer, Thai, Lao and Burmese: where they have no visible effect they are removed before the
 * prompt is shown and sent; elsewhere they are refused. Robolectric at SDK 31 (Android 12's
 * android.icu).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class DeepLinkScriptJoinersTest {
  private val zwnj = "\u200C"
  private val zwsp = "\u200B"
  private val zwj = "\u200D"

  /** Accepted as [expected] (the text shown and sent), with [removed] characters taken out. */
  private fun assertCleaned(query: String, expected: String, removed: Int, joining: Int = 0) {
    val review = DeepLinkPrompt.review(query)
    assertTrue("expected approvable: ${query.map { it.code.toString(16) }}", review is DeepLinkPrompt.Review.Approvable)
    review as DeepLinkPrompt.Review.Approvable
    assertEquals(expected, review.query)
    assertEquals(removed, review.removedCount)
    assertEquals(joining, review.joiningCount)
    // What is shown is exactly what is sent; the raw text is never sent.
    assertEquals(expected, DeepLinkPrompt.shownText(review))
    assertEquals(expected, DeepLinkPrompt.textToSend(query, approvedQuery = expected))
    if (removed > 0) assertNull(DeepLinkPrompt.textToSend(query, approvedQuery = query))
  }

  private fun assertRefused(query: String, reason: Reason) {
    val review = DeepLinkPrompt.review(query)
    assertTrue("expected refusal: ${query.take(40).map { it.code.toString(16) }}", review is DeepLinkPrompt.Review.Refused)
    assertTrue("reasons ${(review as DeepLinkPrompt.Review.Refused).reasons}", review.reasons.contains(reason))
    assertNull(DeepLinkPrompt.textToSend(query, approvedQuery = query))
  }

  // ---- Persian and Urdu ZWNJ ----

  private val kar = "\u06A9\u0627\u0631"
  private val ha = "\u0647\u0627"
  private val seda = "\u0635\u062F\u0627"
  private val be = "\u0628\u06D2"
  private val shumar = "\u0634\u0645\u0627\u0631"
  private val existing = "\u0645\u06CC${zwnj}\u062E\u0648\u0627\u0647\u0645" // mi-ZWNJ-khaham: strict context

  @Test
  fun zwnjWithNoVisibleEffectIsRemoved() {
    assertCleaned(kar + zwnj + ha, kar + ha, removed = 1)
    assertCleaned(seda + zwnj + ha, seda + ha, removed = 1)
    assertCleaned(be + zwnj + shumar, be + shumar, removed = 1)
    assertCleaned("$kar$zwnj$ha $seda$zwnj$ha $be$zwnj$shumar", "$kar$ha $seda$ha $be$shumar", removed = 3)
    // marks before the ZWNJ stay with their letter
    assertCleaned("\u0631\u064E$zwnj\u0647", "\u0631\u064E\u0647", removed = 1)
  }

  @Test
  fun zwnjThatChangesTheDisplayKeepsItsPlace() {
    assertCleaned(existing, existing, removed = 0, joining = 1)
    val book = "\u06A9\u062A\u0627\u0628${zwnj}\u0647\u0627" // beh before: strict context
    assertCleaned(book, book, removed = 0, joining = 1)
    assertCleaned("$existing $kar$zwnj$ha", "$existing $kar$ha", removed = 1, joining = 1)
  }

  @Test
  fun zwnjBesideDigitsLatinWhiteSpacePunctuationAtAnEndOrDoubledIsStillRefused() {
    val beh = "\u0628"
    assertRefused("\u06F1$zwnj$beh", Reason.JOINER_CONTEXT)
    assertRefused("$beh$zwnj\u06F1", Reason.JOINER_CONTEXT)
    assertRefused("1$zwnj$beh", Reason.JOINER_CONTEXT)
    assertRefused("a$zwnj$beh", Reason.JOINER_CONTEXT)
    assertRefused("$beh${zwnj}a", Reason.JOINER_CONTEXT)
    assertRefused("\u0627 $zwnj$beh", Reason.JOINER_CONTEXT)
    assertRefused("\u0627$zwnj $beh", Reason.JOINER_CONTEXT)
    assertRefused("\u0627\n$zwnj$beh", Reason.JOINER_CONTEXT)
    assertRefused("\u0627\u060C$zwnj$beh", Reason.JOINER_CONTEXT)
    assertRefused("\u0627$zwnj\u061F$beh", Reason.JOINER_CONTEXT)
    assertRefused("$zwnj\u0627$beh", Reason.JOINER_CONTEXT)
    assertRefused("\u0627$beh$zwnj", Reason.JOINER_CONTEXT)
    assertRefused("\u0627$zwnj$zwnj$beh", Reason.JOINER_CONTEXT)
    assertRefused("\u0627$zwnj$zwj$beh", Reason.JOINER_CONTEXT)
    assertRefused("\u05D0$zwnj\u05D1", Reason.JOINER_CONTEXT) // Hebrew is not Arabic script
    // a mark right after the ZWNJ: removing it would change which letter the mark sits on
    assertRefused("\u0631$zwnj\u064E\u0647", Reason.JOINER_CONTEXT)
    assertRefused("\u0631\u064E$zwnj\u064E\u0647", Reason.JOINER_CONTEXT)
  }

  @Test
  fun removedCharactersAreNotCountedButAreCapped() {
    val unit = "\u0627${zwnj}\u0628\u0628\u0628\u0628" // five visible characters per ZWNJ
    val ok = DeepLinkPrompt.review(unit.repeat(256)) as DeepLinkPrompt.Review.Approvable
    assertEquals(256, ok.removedCount)
    assertEquals(0, ok.joiningCount)
    assertEquals(unit.replace(zwnj, "").repeat(256), ok.query)
    assertRefused(unit.repeat(257), Reason.TOO_MANY_REMOVED)
    // mostly filler
    assertRefused(("\u0627$zwnj").repeat(100) + "\u0628", Reason.TOO_MANY_REMOVED)
    assertRefused(("\u0627${zwnj}\u0628").repeat(100), Reason.TOO_MANY_REMOVED)
  }

  // ---- zero-width space in Khmer, Thai, Lao and Burmese ----

  private val khmer = "\u1781\u17D2\u1789\u17BB\u17C6${zwsp}\u1785\u1784\u17CB${zwsp}\u1791\u17C5${zwsp}\u1795\u17D2\u1791\u17C7"
  private val burmese = "\u1019\u103C\u1014\u103A\u1019\u102C${zwsp}\u1005\u102C"
  private val thai = "\u0E09\u0E31\u0E19${zwsp}\u0E44\u0E1B"
  private val lao = "\u0EAA\u0EB0\u0E9A\u0EB2${zwsp}\u0E8D\u0E94\u0EB5"

  @Test
  fun zwspBetweenLettersOfOneScriptIsRemoved() {
    assertCleaned(khmer, khmer.replace(zwsp, ""), removed = 3)
    assertCleaned(burmese, burmese.replace(zwsp, ""), removed = 1)
    assertCleaned(thai, thai.replace(zwsp, ""), removed = 1)
    assertCleaned(lao, lao.replace(zwsp, ""), removed = 1)
    assertCleaned("$khmer\n$thai", (khmer + "\n" + thai).replace(zwsp, ""), removed = 4)
    // after a mark of the script, before a letter of it
    assertCleaned("\u1781\u17BB${zwsp}\u1782", "\u1781\u17BB\u1782", removed = 1)
  }

  @Test
  fun zwspAnywhereElseIsRefused() {
    val k1 = "\u1781"
    val k2 = "\u1782"
    assertRefused("a${zwsp}b", Reason.FORMAT_CHARACTER)
    assertRefused("$k1${zwsp}b", Reason.FORMAT_CHARACTER)
    assertRefused("a$zwsp$k1", Reason.FORMAT_CHARACTER)
    assertRefused("$k1$zwsp\u0E01", Reason.FORMAT_CHARACTER) // Khmer then Thai
    assertRefused("\u0E01$zwsp\u0E81", Reason.FORMAT_CHARACTER) // Thai then Lao
    assertRefused("$k1$zwsp\u17E1", Reason.FORMAT_CHARACTER)
    assertRefused("\u17E1$zwsp$k1", Reason.FORMAT_CHARACTER)
    assertRefused("$k1 $zwsp$k2", Reason.FORMAT_CHARACTER)
    assertRefused("$k1$zwsp $k2", Reason.FORMAT_CHARACTER)
    assertRefused("$k1\n$zwsp$k2", Reason.FORMAT_CHARACTER)
    assertRefused("$zwsp$k1$k2", Reason.FORMAT_CHARACTER)
    assertRefused("$k1$k2$zwsp", Reason.FORMAT_CHARACTER)
    assertRefused("$k1$zwsp$zwsp$k2", Reason.FORMAT_CHARACTER)
    assertRefused("$k1$zwsp$zwnj$k2", Reason.FORMAT_CHARACTER)
    assertRefused("$k1$zwj$zwsp$k2", Reason.FORMAT_CHARACTER)
    // a mark right after: removing the ZWSP would move the mark to another base
    assertRefused("$k1$zwsp\u17BB", Reason.FORMAT_CHARACTER)
    assertRefused("\u4E2D$zwsp\u6587", Reason.FORMAT_CHARACTER)
    assertRefused("\u05D0$zwsp\u05D1", Reason.FORMAT_CHARACTER)
    assertRefused("\u0628$zwsp\u0628", Reason.FORMAT_CHARACTER)
    assertRefused("\u0915$zwsp\u0916", Reason.FORMAT_CHARACTER)
  }

  @Test
  fun zwspRemovalIsCapped() {
    assertRefused(("\u1781$zwsp").repeat(100) + "\u1781", Reason.TOO_MANY_REMOVED)
    val word = "\u1781\u1782\u1783\u1784\u1785"
    assertCleaned((word + zwsp).repeat(256) + word, word.repeat(257), removed = 256)
    assertRefused((word + zwsp).repeat(257) + word, Reason.TOO_MANY_REMOVED)
  }

  @Test
  fun nothingIsRemovedForAnyOtherCharacterOrScript() {
    val plain = "Hello \u4E2D\u6587 \u05E9\u05DC\u05D5\u05DD \u0915\u0916 \uD83D\uDE00 caf\u00E9 \u0645\u06CC${zwnj}\u062E"
    val review = DeepLinkPrompt.review(plain) as DeepLinkPrompt.Review.Approvable
    assertEquals(plain, review.query)
    assertEquals(0, review.removedCount)
    // cleaning leaves every character other than ZWNJ and ZWSP alone, in every context
    assertEquals(plain, JoiningCharacters.clean(plain).text)
    for (c in 0..0x10FFFF) {
      if (c == 0x200C || c == 0x200B || c in 0xD800..0xDFFF) continue
      if (c % 7 != 0 && c !in 0x0600..0x06FF && c !in 0x1780..0x17FF) continue
      val t = "\u0628" + String(Character.toChars(c)) + "\u0628"
      assertEquals(t, JoiningCharacters.clean(t).text)
    }
  }
}
