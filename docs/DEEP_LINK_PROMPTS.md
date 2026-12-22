<!--
SPDX-FileCopyrightText: 2026 DesignForFailure
SPDX-License-Identifier: AGPL-3.0-or-later
-->
# Deep-link prompts: what is accepted and why

A link can carry a prompt for the agent (any app can fire one). The approval dialog shows the whole
prompt in a scrollable box. Under the box is a footer that always has its full height: the length of the
prompt ("N characters, M lines"), a note "This prompt does not fit in the box. Scroll to read all of it."
whenever the text is taller than the box, and the Send and Cancel buttons. Above the box, when there are any,
the number of joining characters and, when characters with no visible effect were removed, how many. The
text sent is the text shown. Code: `DeepLinkPrompt.kt`, `JoiningCharacters.kt`,
`DeepLinkApprovalDialog.kt`. Tests: `DeepLinkPromptTest`, `DeepLinkDisplayTest`, `DeepLinkDialogCountTest`,
`DeepLinkWhiteSpaceTest`, `DeepLinkApprovalDialogTest`, `DeepLinkScriptJoinersTest`, `JoiningCharactersTest`.

## Refused outright

Bidirectional controls and isolates, every other format (Cf) character (except the joining characters
below), Unicode tag characters outside the three flags below, private-use and unassigned code points,
unpaired surrogates, controls other than newline and tab (this includes U+000B, U+000C, U+000D and
U+0085), line and paragraph separators (U+2028, U+2029), invisible filler letters, variation selectors
other than U+FE0E and U+FE0F, U+FE0E and U+FE0F anywhere outside the rule below, more than 8
consecutive nonspacing or enclosing marks and any such mark whose base is white space (see "Stacked
marks"), and a longer prompt that is mostly unusual white space (see "White space"). Refusal, not stripping: the person is
told the reason, nothing is sent. The line-break controls are refused rather than read as line breaks
because renderers differ on them; refusing them keeps every blank line a plain line feed.

## White space (the only text the app changes)

Before the prompt is analysed, shown, counted and sent, two things are collapsed. "White space" means
what Unicode says: the White_Space property or any space, line or paragraph separator (U+0020, tab,
U+00A0, U+1680, U+2000 to U+200A, U+202F, U+205F, U+3000, and the line-break controls above, which are
refused instead).

* A line is blank when every code point in it is white space. Every run of two or more blank lines
  becomes one empty line. (Before this change only spaces and tabs counted, so about 1,950 lines each
  holding one no-break or ideographic space pushed the real text far below the visible part of the dialog.)
* A run of more than one non-ASCII space character inside a line (no-break, ideographic, en, em, narrow
  no-break and the other space separators) becomes one ordinary space. Two ideographic spaces at the very
  start of a line (the Chinese paragraph indent) and a single non-ASCII space (a narrow no-break space
  before a French colon, in Mongolian suffixes) stay. Collapsing was chosen over refusing non-ASCII spaces
  because those spaces are ordinary typography in French, Mongolian, Chinese, Japanese and many other
  languages.
* A run of more than 8 white-space characters of any kind (ASCII spaces and tabs included) becomes one
  ordinary space. Runs of up to 8 are kept: indentation and alignment.

Two refusals complete this:

* A nonspacing or enclosing mark with no visible base (at the start of the prompt, after white space or a line break, with only a joiner or zero-width space before it, or after a variation selector other than the keycap U+20E3 after U+FE0F) is refused with
  the reason "combining marks on white space (a mark needs a visible base)". A mark on a space draws on
  nothing, and a run of spaces each carrying a mark was a way to make a prompt wrap into many screen lines.
  A zero-width joiner or space between the base and the mark does not change the base.
* A prompt longer than 200 characters in which white space other than single ASCII spaces and line breaks
  (tabs, runs of two or more ASCII spaces, every non-ASCII space) makes up more than a quarter of the
  characters is refused ("too much white space other than ordinary spaces"). Normal prose, code with
  ordinary indentation and French typography stay far below that; padding does not.

What is shown is the collapsed text, its counts are the collapsed text's, and exactly that text is sent.

## Visible filler, the length of the prompt and the layout of the dialog

A prompt padded with visible characters, for example 2,000 lines holding one dot each, is not refused: it
can be read, and the text before the payload is all there. Nothing can prevent visible filler; the dialog
makes sure the reader is told. The dialog says "N characters, M lines" in the footer, always, with the
characters first: M is the number of line breaks plus one, and a long line wraps into more lines on the
screen, a number that depends on the screen and that the dialog does not claim. When the text is taller
than the box, the footer adds "This prompt does not fit in the box. Scroll to read all of it." The note
follows the real overflow state of the box's scroll container, not a character count (before the box has
been measured the note is shown too). Nothing forces a person to scroll.

Layout, so that the note cannot be clipped: the header (title, text, notes) and the footer (length line,
note, buttons) always have their full height. The prompt box takes the remaining height, scrolls, and is
never shorter than three lines of text (or the whole prompt, when it is shorter). When the window cannot hold
that minimum box plus the header and the footer (a phone in landscape, a small screen, a large font), the
whole dialog content scrolls instead, with the length line, the note and the buttons at its end: the note
is before Send in that scroll, so it is never out of sight while Send is in sight. `DeepLinkApprovalDialogTest`
lays out the real dialog at 320x480 portrait, a phone in portrait and landscape, a small landscape screen
and the largest display size, at font scales 1.0, 1.3 and 2.0, and checks this.

## Stacked marks

More than 8 consecutive nonspacing (Mn) or enclosing (Me) marks, counted from the code point after a
base up to the next code point that is not a mark, a ZWJ, a ZWNJ or a ZWSP, are refused with the reason
"more than 8 combining marks stacked on one character". A joiner or zero-width space does not restart the
count. Spacing marks (Mc) are not counted: they take up room of their own. A mark needs a visible base: a
nonspacing or enclosing mark after white space or a line break is refused (see "White space").

Why 8: the longest runs found in real text (marks counted as above):

| Text | Longest run | Example |
|---|---|---|
| Hebrew Bible with vowels and cantillation (Westminster Leningrad Codex: Genesis, Exodus, Leviticus, Numbers, Deuteronomy, Psalms, Isaiah, Job, Proverbs; 11 MB of XML) | 5 (once; 4 only 1,063 times) | shin, shin dot, dagesh, qamats, two accents |
| Qur'an, Uthmani text with all marks (Tanzil, 0.76 million characters) | 4 (once) | reh, fatha, dagger alif, hamza above, sukun |
| Rigveda with Vedic accents (Saswara edition, Devanagari, 0.28 million characters) | 3 (37 times) | ta, vowel sign u, anusvara, double svarita |
| Vietnamese, decomposed (NFD; Wikipedia sample; the orthography allows a vowel-quality mark and one tone mark) | 2 | o, dot below, circumflex |
| Thai (Wikipedia sample; the orthography allows a vowel and a tone mark) | 2 | consonant, vowel above, tone mark |
| Khmer, Hindi, Persian, Tibetan (small Wikipedia samples of a few hundred characters) | 2, 2, 1, 3 | |

Tibetan stacks of Sanskrit transliteration (several subjoined consonants plus vowel signs and
anusvara) and heavily marked Vedic text were not found beyond 5 or 6 in the cases checked but were not
measured on a large corpus; 8 leaves room above the largest measured run (5). The Unicode stream-safe
limit is 30 and is the upper bound; 8 stacked marks are already tall, and 30 draw over neighbouring
lines. Legitimate text above 8 is refused with a reason (fails safe), not cut.

## Joining characters accepted in context

Joining characters draw nothing of their own, so each one needs a job. A ZWJ or ZWNJ needs a visible character on each side; a variation selector has its base before it and is checked on what follows (see its row).

| Character | Accepted when |
|---|---|
| ZWJ U+200D | between two emoji elements, at most 5 elements in a chain. An element is an Extended_Pictographic emoji that has emoji presentation by default (Emoji_Presentation), or that has a variation sequence (table below) and carries an explicit U+FE0F, or that is an Emoji_Modifier_Base followed by an emoji modifier; a text-presentation symbol without U+FE0F (for example a bare heart or skull) is not an element, before or after the ZWJ; or directly after a virama (canonical combining class 9, RFC 5892 Appendix A.2); or between a letter and a virama (Bengali ra + ZWJ + virama + ya; an extension of A.2 because the RFC rule alone refuses common Bengali words) |
| ZWNJ U+200C | directly after a virama; or between joining letters as in RFC 5892 Appendix A.1 (Joining_Type L or D, any T, ZWNJ, any T, R or D), up to 8 transparent marks on each side. Any other ZWNJ is refused, except the removable case in the next section |
| U+FE0F, U+FE0E | directly after a code point that has an emoji and text variation sequence in Unicode's `emoji-variation-sequences.txt` (table below), not after anything else: not after a letter, an emoji modifier or another selector. For the ASCII digits, `#` and `*` (which are in that file for the keycap) only U+FE0F is accepted, and only when U+20E3 (combining enclosing keycap) follows immediately; U+FE0E after them is refused. After the selector must come the end of the prompt, white space, a ZWJ (which then needs its own context) or a visible character that is not a joining character |
| Tags | only U+1F3F4 + the five tags of `gbeng`, `gbsct` or `gbwls` + U+E007F (England, Scotland, Wales) |

Caps, counted on the text that is shown and sent: 256 joining characters in all (the dialog shows
this count: ZWJ, ZWNJ, variation selectors and the six tags of a flag); 16 flags; ZWNJ and non-emoji
ZWJ together at most one per four other visible characters (the first four are always allowed). A
joiner at the start or end of the prompt, beside white space or a line break, or next to another
joiner is refused (it cannot satisfy the "visible character on each side" rule).

## Characters with no visible effect are removed

A character that changes nothing on screen must not reach the agent, because a sender could use its
presence or absence as a hidden bit. Two cases are therefore removed, once, before analysis, counting,
display and sending (so what is shown is exactly what is sent):

* A ZWNJ between two Arabic-script letters (up to 8 transparent marks before it) where the strict
  context above does not hold, because the letter before it does not join forward (Persian kar + ZWNJ +
  ha, seda + ZWNJ + ha; Urdu be + ZWNJ + shumar). The word is shown and sent without it. Where the strict
  context holds (mi + ZWNJ + khaham, ketab + ZWNJ + ha) the ZWNJ changes the shape and stays.
* A ZWSP (U+200B) between two letters of the same one of Khmer, Thai, Lao or Burmese (Myanmar), or after a
  mark of that script and before a letter of it: it hints at line breaks. After a Khmer coeng or a Myanmar
  virama or asat it can also separate a cluster; see "Known limits" for that case.

Nothing else is ever removed: in every other script, position or beside digits, Latin, white space,
punctuation, at either end of the prompt, doubled, or between two scripts, a ZWNJ or ZWSP is refused as
before. If removing would move a mark to a different base (a mark right after the ZWNJ or ZWSP) the
character is left in place and refused instead. Removed characters do not count toward the 256, but at
most 256 may be removed and at most one per four other visible characters (the first four free), or the
prompt is refused ("too many invisible formatting characters with no effect"). The dialog says how many
were removed.

## Choices

* The broad Emoji property is not used to place a selector: it holds the digits, `#` and `*` and many emoji with
  no variation sequence, so selectors could be scattered through ordinary text as hidden carriers.

* ZWNJ uses the RFC 5892 A.1 form, not the broader UAX #31 form (a letter of a script before a letter of the
  same script). The broad form would allow a ZWNJ between Latin letters, which is the hiding case. Persian and
  Urdu keyboards also produce a ZWNJ after letters that do not join forward, where it changes nothing; accepting
  it would leave an invisible bit per occurrence, so it is removed instead (as is the Khmer, Thai, Lao and
  Burmese word-break ZWSP).
* Emoji sequences are checked by structure, not against the list of recommended sequences. The platform can
  answer "is this a recommended sequence" (`UProperty.RGI_EMOJI_ZWJ_SEQUENCE`) only from Android 14 (API 34),
  the app's minimum is Android 12 (API 31), and the answer depends on the OS version. Hiding capacity is
  bounded by the structure and the caps instead: a joiner always has a visible emoji on both sides.
* The three flags are an exact list, not "any tag sequence": other tag sequences are valid syntax but not
  recommended flags, and tag characters are the classic hidden-text carrier.

## Unicode data

Every Unicode property the checks use (general category, White_Space, scripts, joining types, combining
classes, emoji properties) comes from `android.icu`, never from `java.lang.Character`, whose data is the JVM's
(JDK 21: Unicode 15) in unit tests. Android 12 carries ICU 69, Unicode 13, and the unit tests run that same
`android.icu` under Robolectric (`@Config(sdk = [31])`), so a test and a device agree; `DeepLinkDisplayTest` checks
the version (13) and that U+1FAE0 (Unicode 14) is refused as unassigned. Newer OS versions carry newer data and
may accept more; they have not been run.

Variation sequences: ICU has no property for "has an emoji or text variation sequence" (`android.icu` at API 31
offers `EMOJI`, `EMOJI_PRESENTATION`, `EMOJI_MODIFIER`, `EMOJI_MODIFIER_BASE`, `EXTENDED_PICTOGRAPHIC` and the
`RGI_*` sets, none of which is this set), so the app carries a table, `EmojiVariationBases.kt`, generated by
`scripts/generate_emoji_variation_table.py` from
<https://www.unicode.org/Public/13.0.0/ucd/emoji/emoji-variation-sequences.txt> (Unicode 13.0, the version of
Android 12's ICU 69; the file date and sha256 are in the generated file's header). 354 code points. The data is
under the Unicode terms of use (`Unicode-DFS-2016`, `LICENSES/Unicode-DFS-2016.txt`), is listed in
`REUSE.toml` and `third_party_notices/manifest.txt`, and its notice is in the app's `THIRD_PARTY_NOTICES.txt`.

`android.icu.lang.UCharacter` (API 24; `EXTENDED_PICTOGRAPHIC` API 29; `EMOJI`, `EMOJI_PRESENTATION`, `EMOJI_MODIFIER`, `EMOJI_MODIFIER_BASE` API 28;
`JOINING_TYPE`, canonical combining class API 24), so everything used exists at the minimum SDK 31.

## Not covered (refused), and why

* A joiner at the end of a word, before white space or at the end of the prompt: the explicit halant at the end
  of a Hindi, Telugu or Malayalam word, the older Malayalam chillu spelled with a trailing ZWJ, the Bengali
  khanda ta spelled that way, and legacy Sorani heh + ZWNJ at the end of a word. The joiner has no visible
  character after it, so a hidden joiner at an end of a prompt could not be told from a legitimate one; the
  modern atomic spellings of these (U+0D7A..U+0D7F chillu, U+09CE khanda ta, U+06D5) are accepted.
* The Mongolian vowel separator U+180E and the free variation selectors U+180B..U+180D and U+180F: they are
  format characters or selectors with no visible form of their own, are pervasive in traditional Mongolian, and
  have no context rule that tells a legitimate one from a hidden one. Modern Cyrillic Mongolian is unaffected.
* Emoji ZWJ sequences whose text-presentation element lacks U+FE0F (for example heart + ZWJ + fire written
  without the selector): without U+FE0F that element is a text symbol, and a ZWJ beside a text symbol is the
  hiding case.
* Any emoji or script newer than the device's Unicode data (Unicode 13 on Android 12, so for example
  U+1FAE0 melting face): unassigned there, refused as "unassigned code points". Newer Android versions accept them.
* ZWNJ next to digits, Latin, white space or punctuation, or more than 8 marks beside a ZWNJ; ZWJ in
  Arabic-script text to force a joined form; ZWJ or ZWNJ in Latin or CJK text (some orthographies); Khmer ZWNJ
  after a register shifter.
* Standardized variation sequences of CJK ideographs; subdivision flags other than England, Scotland and Wales.
* Text that looks wrong without invisible characters: homoglyphs (Cyrillic or Greek look-alikes) are not detected.
* Whether the on-device model acts on text a person cannot read was not tested; per-call approval of tools
  and the 4000-character limit remain the protection there.

## What can still be hidden, and how much

* Invisible characters: at most 256 joining characters per prompt (a bounded 32-byte bit channel), each one
  counted in the dialog, only in the contexts where they change the display or are an emoji joiner; no
  readable hidden text (tag characters are confined to three flags). The ZWNJ after a non-joining
  Arabic-script letter and the Khmer, Thai, Lao and Burmese ZWSP add no hidden capacity: they are removed
  before the prompt is shown. Measured accepted examples: 64 chains of 5 emoji with 256 ZWJ; 256 x emoji +
  U+FE0F; 16 flags.
* White space: no more than one blank line in a row; no run of more than one non-ASCII space (except the
  two-space ideographic indent at the start of a line); no run of more than 8 white-space characters of
  any kind; no mark on white space; and no long prompt that is mostly unusual white space. Padding is
  therefore collapsed or refused. What is left is bounded by the 4,000-character limit, but it is not
  nothing: up to a quarter of a long prompt can still be white space, and ASCII spaces are kept in runs of
  up to 8. The dialog always states the length and, when the text overflows the box, tells the reader to
  scroll; it does not claim that the real text is in the visible part.
* Marks: at most 8 per base character, so 4,000 characters can hold roughly 440 stacks of 8.
* Visible filler: a 4,000-character prompt can still hold about 2,000 short lines (for example a dot per
  line), and visible characters cannot be told from filler. It is shown in full and the dialog gives the
  character and line counts and the "scroll" note, which cannot be clipped, but a person has to scroll to
  read it; nothing forces them to. This cannot be prevented.
* Look-alike letters (homoglyphs) and the model's reaction to unreadable text: not addressed.

## Known limits (they fail safe)

* A ZWSP after a Khmer coeng or a Myanmar kinzi (a virama or asat) and before a letter of the script is
  removed like any other no-effect ZWSP, but there the ZWSP does separate the cluster: with it the coeng
  stands alone, without it the letter forms a subscript conjunct. The conjunct is what is shown and what is
  sent, so nothing is hidden, but the removal changes how that text looks. Real text does not contain
  virama + ZWSP + consonant. Not changed in this round.
* In the ratio that limits removals (at most one removed character per four visible ones) combining marks
  count as visible characters, so a base with three marks and a ZWNJ, repeated, can be accepted with one
  removal per four code points. Removed characters are never sent; this only means the ratio is looser than
  it reads. Not changed in this round.
