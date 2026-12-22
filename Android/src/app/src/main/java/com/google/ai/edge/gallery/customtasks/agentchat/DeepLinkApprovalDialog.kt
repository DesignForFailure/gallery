// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.customtasks.agentchat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.roundToInt

/** Test tags of the parts of [DeepLinkApprovalDialog]. */
internal object ApprovalTags {
  const val CONTENT = "approval-content"
  const val PROMPT = "approval-prompt"
  const val LENGTH = "approval-length"
  const val NOTE = "approval-note"
  const val SEND = "approval-send"
  const val CANCEL = "approval-cancel"
}

/** The prompt box is never shorter than this many lines of text (or the whole prompt, if shorter). */
internal const val APPROVAL_MIN_PROMPT_LINES = 3

/**
 * The dialog that asks whether a prompt from a link may be sent to the agent.
 *
 * Layout: a header (title, what this is, notes on joining and removed characters), the prompt box,
 * and a footer (the length line, the "does not fit" note when the box overflows, and the buttons).
 * The header and footer always have their full height. The prompt box takes the space left and
 * scrolls; it is never shorter than [APPROVAL_MIN_PROMPT_LINES] lines of text. When the window is too
 * small for that minimum box plus the header and footer, the whole content scrolls instead, with the
 * buttons at its end, so the note is never out of sight while Send is in sight.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeepLinkApprovalDialog(
  review: DeepLinkPrompt.Review.Approvable,
  onSend: () -> Unit,
  onCancel: () -> Unit,
) {
  val promptScroll = rememberScrollState()
  val contentScroll = rememberScrollState()
  val bodySmall = MaterialTheme.typography.bodySmall
  val lineHeight: TextUnit = if (bodySmall.lineHeight.isSpecified) bodySmall.lineHeight else 16.sp
  // The real overflow state of the scroll container. Before the first layout the range is unknown
  // (maxValue is Int.MAX_VALUE), which reads as "does not fit" until the box has been measured.
  val doesNotFit = promptScroll.canScrollForward || promptScroll.canScrollBackward

  Dialog(onDismissRequest = onCancel) {
    Surface(
      modifier = Modifier.padding(vertical = 16.dp).sizeIn(minWidth = 280.dp, maxWidth = 560.dp),
      shape = AlertDialogDefaults.shape,
      color = AlertDialogDefaults.containerColor,
      tonalElevation = AlertDialogDefaults.TonalElevation,
    ) {
      BoxWithConstraints {
        val viewportHeight = constraints.maxHeight
        Layout(
          modifier = Modifier.testTag(ApprovalTags.CONTENT).verticalScroll(contentScroll),
          content = {
            // 0: header
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp)) {
              Text("Send this prompt?", style = MaterialTheme.typography.headlineSmall)
              Text(
                "A link asks to send the prompt below, exactly as it is shown, to the agent. The " +
                  "agent can use its tools for it. Only send it if you trust where the link came from.",
                modifier = Modifier.padding(top = 16.dp),
              )
              if (review.joiningCount > 0) {
                Text(
                  "It contains ${review.joiningCount} joining characters (used inside emoji, flags " +
                    "and some scripts). They show no mark of their own, so the text is longer than " +
                    "it looks.",
                  modifier = Modifier.padding(top = 8.dp),
                  style = bodySmall,
                )
              }
              if (review.removedCount > 0) {
                Text(
                  "${review.removedCount} invisible formatting characters with no effect were " +
                    "removed; what is shown is what will be sent.",
                  modifier = Modifier.padding(top = 8.dp),
                  style = bodySmall,
                )
              }
            }
            // 1: the prompt box (scrolls on its own)
            Box(Modifier.padding(horizontal = 24.dp).testTag(ApprovalTags.PROMPT)) {
              Text(
                DeepLinkPrompt.shownText(review),
                modifier = Modifier.verticalScroll(promptScroll),
                style = bodySmall,
              )
            }
            // 2: footer
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp)) {
              Text(
                "${review.length} characters, ${review.lineCount} lines (counted at line breaks; " +
                  "a long line wraps into more on screen).",
                modifier = Modifier.testTag(ApprovalTags.LENGTH),
                style = bodySmall,
              )
              if (doesNotFit) {
                Text(
                  "This prompt does not fit in the box. Scroll to read all of it.",
                  modifier = Modifier.padding(top = 4.dp).testTag(ApprovalTags.NOTE),
                  style = bodySmall,
                  fontWeight = FontWeight.Bold,
                )
              }
              FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                TextButton(onClick = onCancel, modifier = Modifier.testTag(ApprovalTags.CANCEL)) {
                  Text("Cancel")
                }
                Button(onClick = onSend, modifier = Modifier.testTag(ApprovalTags.SEND)) {
                  Text("Send")
                }
              }
            }
          },
        ) { measurables, c ->
          val width = if (c.hasBoundedWidth) c.maxWidth else c.minWidth
          val tight = Constraints(minWidth = width, maxWidth = width)
          val header = measurables[0].measure(tight)
          val footer = measurables[2].measure(tight)
          val natural = measurables[1].maxIntrinsicHeight(width)
          val minimum = minOf(natural, (APPROVAL_MIN_PROMPT_LINES * lineHeight.toPx()).roundToInt())
          val room = viewportHeight - header.height - footer.height
          // The box takes the room that is left; it is never below the minimum. If there is not
          // room for the minimum, the content is taller than the window and scrolls as a whole.
          val boxHeight = if (room >= minimum) minOf(natural, room) else minimum
          val box = measurables[1].measure(Constraints.fixed(width, boxHeight))
          layout(width, header.height + box.height + footer.height) {
            header.placeRelative(0, 0)
            box.placeRelative(0, header.height)
            footer.placeRelative(0, header.height + box.height)
          }
        }
      }
    }
  }
}
