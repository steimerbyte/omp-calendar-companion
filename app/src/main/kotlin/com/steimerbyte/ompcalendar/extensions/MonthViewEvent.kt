package com.steimerbyte.ompcalendar.extensions

import com.steimerbyte.ompcalendar.models.MonthViewEvent

fun MonthViewEvent.shouldStrikeThrough() = isTaskCompleted || isAttendeeInviteDeclined || isEventCanceled
