package com.steimerbyte.ompcalendar.extensions

import com.steimerbyte.ompcalendar.models.ListEvent

fun ListEvent.shouldStrikeThrough() = isTaskCompleted || isAttendeeInviteDeclined || isEventCanceled
