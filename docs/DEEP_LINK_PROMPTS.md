<!--
SPDX-FileCopyrightText: 2026 DesignForFailure
SPDX-License-Identifier: AGPL-3.0-or-later
-->
# Deep-link prompts: what is accepted and why

A link can carry a prompt for the agent (any app can fire one). The approval dialog shows the whole
prompt, the number of characters and, when there are any, the number of joining characters; the text
sent is the text shown. Code: `DeepLinkPrompt.kt`, `JoiningCharacters.kt`. Tests: `DeepLinkPromptTest`,
`JoiningCharactersTest`.

## Refused outright

Bidirectional controls and isolates, every other format (Cf) character, Unicode tag characters
outside the three flags below, private-use and unassigned code points, unpaired surrogates, controls
other than newline and tab, line and paragraph separators, invisible filler letters, and variation
selectors other than U+FE0E and U+FE0F. Refusal, not stripping: the person is told, nothing is sent.

## Joining characters accepted in context

Joining characters draw nothing of their own, so each one needs a job and a visible character on each side.

| Character | Accepted when |
|---|---|
| ZWJ U+200D | between two emoji elements (UTS #51: an Extended_Pictographic emoji with optional emoji modifier or U+FE0F), at most 5 elements in a chain; or directly after a virama (canonical combining class 9, RFC 5892 Appendix A.2); or between a letter and a virama (Bengali ra + ZWJ + virama + ya; an extension of A.2 because the RFC rule alone refuses common Bengali words) |
| ZWNJ U+200C | directly after a virama, or between joining letters as in RFC 5892 Appendix A.1 (Joining_Type L or D, any T, ZWNJ, any T, R or D), up to 8 transparent marks on each side |
| U+FE0F, U+FE0E | directly after a code point with the Emoji property, not after an emoji modifier |
| Tags | only U+1F3F4 + the five tags of `gbeng`, `gbsct` or `gbwls` + U+E007F (England, Scotland, Wales) |

Caps, counted on the text that is shown and sent: 256 joining characters in all; 16 flags; ZWNJ and
non-emoji ZWJ at most one per four other visible characters (the first four are always allowed).
A joiner at the start or end of the prompt, beside white space or a line break, or next to another
joiner is refused (it cannot satisfy the "visible character on each side" rule).

## Choices

* ZWNJ uses the RFC 5892 A.1 form, not the broader UAX #31 form (a letter of a script before a letter of the
  same script). The broad form would allow a ZWNJ between Latin letters, which is the hiding case. Typical
  Persian, Urdu and Pashto words (for example the verb prefix mi-, plural -ha, possessive -am) satisfy A.1.
* Emoji sequences are checked by structure, not against the list of recommended sequences. The platform can
  answer "is this a recommended sequence" (`UProperty.RGI_EMOJI_ZWJ_SEQUENCE`) only from Android 14 (API 34),
  the app's minimum is Android 12 (API 31), and the answer depends on the OS version. Hiding capacity is
  bounded by the structure and the caps instead: a joiner always has a visible emoji on both sides.
* The three flags are an exact list, not "any tag sequence": other tag sequences are valid syntax but not
  recommended flags, and tag characters are the classic hidden-text carrier.

## Unicode data

`android.icu.lang.UCharacter` (API 24; `EXTENDED_PICTOGRAPHIC` API 29; `EMOJI`, `EMOJI_MODIFIER` API 28;
`JOINING_TYPE`, canonical combining class API 24), so everything used exists at the minimum SDK 31. Android 12
carries ICU 69, Unicode 13: characters added later are unassigned on such a device and refused. The unit tests
run the real `android.icu` of Android 12 under Robolectric (`@Config(sdk = [31])`), not the JDK's data. Newer
OS versions carry newer data and may accept more; they have not been run.

## Not covered (refused)

* ZWJ or ZWNJ at the end of a word or prompt, or before white space (for example an explicit halant at the end
  of a Hindi or Malayalam word, legacy Malayalam chillu spelled with a trailing ZWJ).
* ZWNJ next to digits, after letters that do not join to the left (alef, dal, reh, waw), or before letters that
  do not join (Persian text that uses ZWNJ in those places), and more than 8 marks beside a ZWNJ.
* ZWJ in Arabic-script text to force a joined form; ZWJ or ZWNJ in Latin or CJK text (some orthographies).
* Standardized variation sequences of CJK ideographs and Mongolian free variation selectors.
* Subdivision flags other than England, Scotland and Wales; emoji and scripts newer than the device's Unicode data.
* Text that looks wrong without invisible characters: homoglyphs (Cyrillic or Greek look-alikes) are not detected.
* Whether the on-device model acts on text a person cannot read was not tested; per-call approval of tools
  and the 4000-character limit remain the protection there.
