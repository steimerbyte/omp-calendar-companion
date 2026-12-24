package com.steimerbyte.ompcalendar.ompweb

import android.content.Context
import com.steimerbyte.ompcalendar.R
import com.steimerbyte.ompcalendar.extensions.calendarsDB
import com.steimerbyte.ompcalendar.extensions.config
import com.steimerbyte.ompcalendar.helpers.LOCAL_CALENDAR_ID
import com.steimerbyte.ompcalendar.models.CalendarEntity

object OmpLocalCalendar {
    /** Prefs so setzen, dass der eine lokale omp-web-Kalender sichtbar ist. */
    fun ensureConfig(context: Context) {
        val config = context.config
        val local = setOf(LOCAL_CALENDAR_ID.toString())
        if (config.displayCalendars != local) {
            config.displayCalendars = local
        }
        if (config.quickFilterCalendars.isNotEmpty()) {
            config.quickFilterCalendars = emptySet()
        }
        if (config.lastUsedLocalCalendarId != LOCAL_CALENDAR_ID) {
            config.lastUsedLocalCalendarId = LOCAL_CALENDAR_ID
        }
    }

    /** Zusaetzlich den lokalen Kalender-Datensatz anlegen/aktualisieren (Background-Thread!). */
    fun ensure(context: Context) {
        ensureConfig(context)
        val appContext = context.applicationContext
        try {
            appContext.calendarsDB.insertOrUpdate(
                CalendarEntity(
                    id = LOCAL_CALENDAR_ID,
                    title = appContext.getString(R.string.omp_calendar_name),
                    color = OmpColors.ACCENT
                )
            )
        } catch (_: Exception) {
        }
    }
}
