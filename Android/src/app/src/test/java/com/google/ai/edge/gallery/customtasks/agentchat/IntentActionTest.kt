// SPDX-FileCopyrightText: 2026 DesignForFailure
// SPDX-License-Identifier: AGPL-3.0-or-later

package com.google.ai.edge.gallery.customtasks.agentchat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentActionTest {
  @Test
  fun intentsThatActWithoutAScreenNeedTheUsersApproval() {
    assertTrue(IntentAction.READ_CALENDAR_EVENTS.needsUserApproval)
    assertTrue(IntentAction.SCHEDULE_NOTIFICATION.needsUserApproval)
  }

  @Test
  fun composeIntentsAndTheClockDoNot() {
    assertFalse(IntentAction.SEND_EMAIL.needsUserApproval)
    assertFalse(IntentAction.SEND_SMS.needsUserApproval)
    assertFalse(IntentAction.CREATE_CALENDAR_EVENT.needsUserApproval)
    assertFalse(IntentAction.GET_CURRENT_DATE_AND_TIME.needsUserApproval)
  }

  @Test
  fun lookupByName() {
    assertEquals(IntentAction.READ_CALENDAR_EVENTS, IntentAction.from("read_calendar_events"))
    assertEquals(null, IntentAction.from("nope"))
  }
}
