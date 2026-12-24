package com.steimerbyte.ompcalendar.interfaces

import com.steimerbyte.ompcalendar.models.Event

interface WeeklyCalendar {
    fun updateWeeklyCalendar(events: ArrayList<Event>)
}
