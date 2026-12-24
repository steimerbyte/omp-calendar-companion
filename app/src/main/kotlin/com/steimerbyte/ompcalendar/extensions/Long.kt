package com.steimerbyte.ompcalendar.extensions

import com.steimerbyte.ompcalendar.helpers.Formatter
import com.steimerbyte.ompcalendar.models.Event

fun Long.isTsOnProperDay(event: Event): Boolean {
    val dateTime = Formatter.getDateTimeFromTS(this)
    val power = 1 shl (dateTime.dayOfWeek - 1)
    return event.repeatRule and power != 0
}
