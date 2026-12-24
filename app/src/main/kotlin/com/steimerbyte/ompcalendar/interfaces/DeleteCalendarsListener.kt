package com.steimerbyte.ompcalendar.interfaces

import com.steimerbyte.ompcalendar.models.CalendarEntity

interface DeleteCalendarsListener {
    fun deleteCalendars(calendars: ArrayList<CalendarEntity>, deleteEvents: Boolean): Boolean
}
