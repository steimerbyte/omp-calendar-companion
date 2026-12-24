package com.steimerbyte.ompcalendar.helpers

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.annotation.ColorRes
import androidx.collection.LongSparseArray
import com.steimerbyte.ompcalendar.R
import com.steimerbyte.ompcalendar.databases.EventsDatabase
import com.steimerbyte.ompcalendar.extensions.calendarsDB
import com.steimerbyte.ompcalendar.extensions.config
import com.steimerbyte.ompcalendar.extensions.eventsDB
import com.steimerbyte.ompcalendar.extensions.seconds
import com.steimerbyte.ompcalendar.models.CalendarEntity
import com.steimerbyte.ompcalendar.models.Event
import com.steimerbyte.ompcalendar.ompweb.OmpErrorKind
import com.steimerbyte.ompcalendar.ompweb.OmpErrors
import com.steimerbyte.ompcalendar.ompweb.OmpEvent
import com.steimerbyte.ompcalendar.ompweb.OmpEventMapper
import com.steimerbyte.ompcalendar.ompweb.OmpLocalCalendar
import com.steimerbyte.ompcalendar.ompweb.OmpResult
import com.steimerbyte.ompcalendar.ompweb.OmpSession
import com.steimerbyte.ompcalendar.ompweb.ompApi
import org.fossify.commons.helpers.CHOPPED_LIST_DEFAULT_SIZE
import org.fossify.commons.helpers.ensureBackgroundThread

class EventsHelper(val context: Context) {
    private val config = context.config
    private val eventsDB = context.eventsDB
    private val calendarsDB = context.calendarsDB

    fun getCalendars(
        activity: Activity,
        showWritableOnly: Boolean,
        callback: (calendars: ArrayList<CalendarEntity>) -> Unit
    ) {
        ensureBackgroundThread {
            var calendars = ArrayList<CalendarEntity>()
            try {
                calendars = ArrayList(calendarsDB.getCalendars())
            } catch (_: Exception) {
            }

            activity.runOnUiThread {
                callback(calendars)
            }
        }
    }

    fun getCalendarsSync() = ArrayList(calendarsDB.getCalendars())

    fun insertOrUpdateCalendar(
        activity: Activity,
        calendar: CalendarEntity,
        callback: ((newCalendarId: Long) -> Unit)? = null
    ) {
        ensureBackgroundThread {
            val calendarId = insertOrUpdateCalendarSync(calendar)
            activity.runOnUiThread {
                callback?.invoke(calendarId)
            }
        }
    }

    fun insertOrUpdateCalendarSync(calendar: CalendarEntity): Long {
        val newId = calendarsDB.insertOrUpdate(calendar)
        if (newId == LOCAL_CALENDAR_ID) {
            OmpLocalCalendar.ensureConfig(context)
        }
        return newId
    }

    fun getCalendarIdWithTitle(title: String) = calendarsDB.getCalendarIdWithTitle(title) ?: -1L

    fun getCalendarIdWithClass(classId: Int) = calendarsDB.getCalendarIdWithClass(classId) ?: -1L

    private fun getLocalCalendarIdWithTitle(title: String) =
        calendarsDB.getLocalCalendarIdWithTitle(title) ?: -1L

    private fun getLocalCalendarIdWithClass(classId: Int) =
        calendarsDB.getLocalCalendarIdWithClass(classId) ?: -1L

    fun getCalendarWithCalDAVCalendarId(calendarId: Int) =
        calendarsDB.getCalendarWithCalDAVCalendarId(calendarId)

    fun deleteCalendars(calendars: ArrayList<CalendarEntity>, deleteEvents: Boolean): Unit {
        val typesToDelete = calendars.filter { it.caldavCalendarId == 0 && it.id != LOCAL_CALENDAR_ID }
        val deleteIds = typesToDelete.mapNotNull { it.id }
        if (deleteIds.isEmpty()) {
            return
        }
        for (calendarId in deleteIds) {
            if (deleteEvents) {
                deleteEventsAndTasksWithCalendarId(calendarId)
            } else {
                eventsDB.resetEventsAndTasksWithCalendarId(calendarId)
            }
        }
        calendarsDB.deleteCalendars(typesToDelete)
    }

    fun insertEvent(
        event: Event,
        addToCalDAV: Boolean,
        showToasts: Boolean,
        enableCalendar: Boolean = true,
        eventOccurrenceTS: Long? = null,
        updateWidgets: Boolean = true,
        callback: ((id: Long) -> Unit)? = null
    ) {
        val input = OmpEventMapper.toInput(event)
        val validationError = OmpEventMapper.validationError(input)
        if (validationError != null) {
            if (showToasts) {
                showToast(OmpErrors.validationMessage(context, validationError))
            }
            return
        }
        when (val result = context.ompApi.createEvent(input)) {
            is OmpResult.Ok -> {
                try {
                    val mapped = OmpEventMapper.fromServer(result.value, localId = null)
                    mapped.id = eventsDB.insertOrUpdate(mapped)
                    OmpLocalCalendar.ensureConfig(context)
                    event.id = mapped.id
                    event.remoteId = mapped.remoteId
                    callback?.invoke(mapped.id!!)
                } catch (_: Exception) {
                    if (showToasts) {
                        showToast(OmpErrors.localizedMessage(context, OmpErrorKind.SERVER))
                    }
                }
            }
            is OmpResult.Failure -> handleFailure(result, showToasts)
        }
    }

    fun insertTask(
        task: Event,
        showToasts: Boolean,
        enableCalendar: Boolean = true,
        callback: () -> Unit
    ) {
        task.id = eventsDB.insertOrUpdate(task)
        callback()
    }

    fun insertEvents(events: ArrayList<Event>, addToCalDAV: Boolean) {
        for (event in events) {
            insertEvent(event, addToCalDAV = false, showToasts = false)
        }
    }

    fun updateEvent(
        event: Event,
        updateAtCalDAV: Boolean,
        showToasts: Boolean,
        enableCalendar: Boolean = true,
        updateWidgets: Boolean = true,
        callback: (() -> Unit)? = null
    ) {
        val existing = try {
            event.id?.let { eventsDB.getEventWithId(it) }
        } catch (_: Exception) {
            null
        }
        if (existing == null || existing.remoteId.isEmpty()) {
            if (showToasts) {
                showToast(context.getString(R.string.omp_error_local_only))
            }
            return
        }
        val input = OmpEventMapper.toInput(event)
        val validationError = OmpEventMapper.validationError(input)
        if (validationError != null) {
            if (showToasts) {
                showToast(OmpErrors.validationMessage(context, validationError))
            }
            return
        }
        when (val result = context.ompApi.updateEvent(existing.remoteId, input)) {
            is OmpResult.Ok -> {
                try {
                    val mapped = OmpEventMapper.fromServer(result.value, localId = existing.id)
                    eventsDB.insertOrUpdate(mapped)
                    event.remoteId = mapped.remoteId
                    callback?.invoke()
                } catch (_: Exception) {
                    if (showToasts) {
                        showToast(OmpErrors.localizedMessage(context, OmpErrorKind.SERVER))
                    }
                }
            }
            is OmpResult.Failure -> handleFailure(result, showToasts)
        }
    }

    fun applyOriginalStartEndTimes(event: Event, oldStartTS: Long, oldEndTS: Long) {
        val originalEvent = eventsDB.getEventOrTaskWithId(event.id!!) ?: return
        val originalStartTS = originalEvent.startTS
        val originalEndTS = originalEvent.endTS

        event.apply {
            val startTSDelta = oldStartTS - startTS
            val endTSDelta = oldEndTS - endTS
            startTS = originalStartTS - startTSDelta
            endTS = if (isTask()) startTS else originalEndTS - endTSDelta
        }
    }

    fun editSelectedOccurrence(
        event: Event,
        eventOccurrenceTS: Long,
        showToasts: Boolean,
        callback: () -> Unit
    ) {
        ensureBackgroundThread {
            event.id = null
            event.repeatRule = 0
            event.repeatInterval = 0
            event.repeatLimit = 0
            event.repetitionExceptions = emptyList()
            if (event.isTask()) {
                insertTask(event, showToasts) { callback() }
            } else {
                insertEvent(event, addToCalDAV = false, showToasts = showToasts) { callback() }
            }
        }
    }

    fun editFutureOccurrences(
        event: Event,
        eventOccurrenceTS: Long,
        showToasts: Boolean,
        callback: () -> Unit
    ) {
        ensureBackgroundThread {
            event.id = null
            if (event.isTask()) {
                insertTask(event, showToasts) { callback() }
            } else {
                insertEvent(event, addToCalDAV = false, showToasts = showToasts) { callback() }
            }
        }
    }

    fun editAllOccurrences(
        event: Event,
        originalStartTS: Long,
        originalEndTS: Long = 0,
        showToasts: Boolean,
        callback: () -> Unit
    ) {
        ensureBackgroundThread {
            applyOriginalStartEndTimes(event, originalStartTS, originalEndTS)
            updateEvent(event, updateAtCalDAV = false, showToasts = showToasts, callback = callback)
        }
    }

    fun deleteAllEvents() {
        ensureBackgroundThread {
            deleteEvents(eventsDB.getEventIds().toMutableList(), true)
        }
    }

    fun deleteEvent(id: Long, deleteFromCalDAV: Boolean, updateWidgets: Boolean = true) {
        deleteEvents(arrayListOf(id), deleteFromCalDAV, updateWidgets)
    }

    fun deleteEventWithResult(id: Long): Boolean {
        val existing = try {
            eventsDB.getEventWithId(id)
        } catch (_: Exception) {
            null
        } ?: return false
        if (existing.remoteId.isEmpty()) {
            showToast(context.getString(R.string.omp_error_local_only))
            return false
        }
        return when (val result = context.ompApi.deleteEvent(existing.remoteId)) {
            is OmpResult.Ok -> {
                try {
                    eventsDB.deleteEvents(listOf(id))
                    true
                } catch (_: Exception) {
                    false
                }
            }
            is OmpResult.Failure -> {
                handleFailure(result, showToasts = true)
                false
            }
        }
    }

    fun deleteEvents(
        ids: MutableList<Long>,
        deleteFromCalDAV: Boolean,
        updateWidgets: Boolean = true
    ) {
        if (ids.isEmpty()) {
            return
        }
        for (id in ids) {
            val existing = try {
                eventsDB.getEventWithId(id)
            } catch (_: Exception) {
                null
            } ?: continue
            if (existing.remoteId.isEmpty()) {
                continue
            }
            when (val result = context.ompApi.deleteEvent(existing.remoteId)) {
                is OmpResult.Ok -> {
                    try {
                        eventsDB.deleteEvents(listOf(id))
                    } catch (_: Exception) {
                    }
                }
                is OmpResult.Failure -> {
                    handleFailure(result, showToasts = true)
                    if (result.kind == OmpErrorKind.UNAUTHORIZED) {
                        return
                    }
                }
            }
        }
    }

    private fun deleteEventsAndTasksWithCalendarId(calendarId: Long) {
        val eventIds = eventsDB.getEventAndTasksIdsByCalendar(calendarId).toMutableList()
        deleteEvents(eventIds, true)
    }

    fun addEventRepeatLimit(eventId: Long, occurrenceTS: Long) {
        val event = eventsDB.getEventOrTaskWithId(eventId) ?: return
        val previousOccurrenceTS = occurrenceTS - event.repeatInterval
        val repeatLimitDateTime =
            Formatter.getDateTimeFromTS(previousOccurrenceTS).withTimeAtStartOfDay()
        val repeatLimitTS = if (event.getIsAllDay()) {
            repeatLimitDateTime.seconds()
        } else {
            repeatLimitDateTime.withTime(23, 59, 59, 0).seconds()
        }
        eventsDB.updateEventRepetitionLimit(repeatLimitTS, eventId)
    }

    fun doCalendarsContainEventsOrTasks(
        calendarIds: ArrayList<Long>,
        callback: (contain: Boolean) -> Unit
    ) {
        ensureBackgroundThread {
            val eventIds = eventsDB.getEventAndTasksIdsByCalendar(calendarIds)
            callback(eventIds.isNotEmpty())
        }
    }

    fun deleteRepeatingEventOccurrence(
        parentEventId: Long,
        occurrenceTS: Long,
        addToCalDAV: Boolean
    ) {
        ensureBackgroundThread {
            val parentEvent =
                eventsDB.getEventOrTaskWithId(parentEventId) ?: return@ensureBackgroundThread
            parentEvent.addRepetitionException(Formatter.getDayCodeFromTS(occurrenceTS))
            eventsDB.updateEventRepetitionExceptions(
                parentEvent.repetitionExceptions.toString(),
                parentEventId
            )
        }
    }

    fun syncFromServer(callback: ((Boolean) -> Unit)? = null) {
        ensureBackgroundThread {
            when (val result = context.ompApi.getCalendar()) {
                is OmpResult.Ok -> {
                    val success = try {
                        replaceCache(result.value)
                        OmpLocalCalendar.ensure(context)
                        true
                    } catch (_: Exception) {
                        showToast(context.getString(R.string.omp_sync_failed))
                        false
                    }
                    callback?.invoke(success)
                }
                is OmpResult.Failure -> {
                    if (result.kind == OmpErrorKind.UNAUTHORIZED) {
                        OmpSession.handleUnauthorized(context)
                    } else {
                        showToast(OmpErrors.localizedMessage(context, result))
                    }
                    callback?.invoke(false)
                }
            }
        }
    }

    private fun replaceCache(serverEvents: List<OmpEvent>) {
        val database = EventsDatabase.getInstance(context)
        database.runInTransaction {
            val localEvents = eventsDB.getAllEvents()
            val byRemoteId = localEvents
                .filter { it.remoteId.isNotEmpty() }
                .associateBy { it.remoteId }
            val serverIds = serverEvents.map { it.id }.toSet()
            val staleIds = localEvents
                .filter { it.remoteId.isEmpty() || it.remoteId !in serverIds }
                .mapNotNull { it.id }
            staleIds.chunked(CHOPPED_LIST_DEFAULT_SIZE).forEach { eventsDB.deleteEvents(it) }
            serverEvents.forEach { remote ->
                val existing = byRemoteId[remote.id]
                val mapped = OmpEventMapper.fromServer(remote, localId = existing?.id)
                eventsDB.insertOrUpdate(mapped)
            }
        }
    }

    fun getEvents(
        fromTS: Long,
        toTS: Long,
        eventId: Long = -1L,
        applyTypeFilter: Boolean = true,
        searchQuery: String = "",
        callback: (events: ArrayList<Event>) -> Unit
    ) {
        ensureBackgroundThread {
            getEventsSync(fromTS, toTS, eventId, applyTypeFilter, searchQuery, callback)
        }
    }

    fun getEventsSync(
        fromTS: Long,
        toTS: Long,
        eventId: Long = -1L,
        applyTypeFilter: Boolean,
        searchQuery: String = "",
        callback: (events: ArrayList<Event>) -> Unit
    ) {
        OmpLocalCalendar.ensureConfig(context)
        val events = ArrayList<Event>()
        try {
            if (applyTypeFilter) {
                val calendarIds = listOf(LOCAL_CALENDAR_ID)
                if (searchQuery.isEmpty()) {
                    events.addAll(
                        eventsDB.getOneTimeEventsFromToWithCalendarIds(
                            toTS,
                            fromTS,
                            calendarIds
                        )
                    )
                } else {
                    events.addAll(
                        eventsDB.getOneTimeEventsFromToWithTypesForSearch(
                            toTS,
                            fromTS,
                            calendarIds,
                            "%$searchQuery%"
                        )
                    )
                }
            } else {
                if (eventId == -1L) {
                    events.addAll(
                        eventsDB.getOneTimeEventsOrTasksFromTo(toTS, fromTS)
                            .filter { it.type == TYPE_EVENT }
                    )
                } else {
                    events.addAll(eventsDB.getOneTimeEventFromToWithId(eventId, toTS, fromTS))
                }
            }
        } catch (_: Exception) {
        }

        events.forEach {
            it.updateIsPastEvent()
            if (it.color == 0) {
                it.color = com.steimerbyte.ompcalendar.ompweb.OmpColors.ACCENT
            }
        }
        callback(events)
    }

    fun createPredefinedCalendar(
        title: String, @ColorRes colorResId: Int, type: Int, caldav: Boolean = false
    ): Long {
        val calendar = CalendarEntity(
            id = null,
            title = title,
            color = context.resources.getColor(colorResId),
            type = type
        )
        val originalCalendarId = getLocalCalendarIdWithTitle(title)
        if (originalCalendarId != -1L) {
            calendar.id = originalCalendarId
        }
        return insertOrUpdateCalendarSync(calendar)
    }

    fun getLocalBirthdaysCalendarId(createIfNotExists: Boolean = true): Long {
        var calendarId = getLocalCalendarIdWithClass(BIRTHDAY_EVENT)
        if (calendarId == -1L && createIfNotExists) {
            val birthdays = context.getString(R.string.birthdays)
            calendarId =
                createPredefinedCalendar(birthdays, R.color.default_birthdays_color, BIRTHDAY_EVENT)
        }
        return calendarId
    }

    fun getAnniversariesCalendarId(createIfNotExists: Boolean = true): Long {
        var calendarId = getLocalCalendarIdWithClass(ANNIVERSARY_EVENT)
        if (calendarId == -1L && createIfNotExists) {
            val anniversaries = context.getString(R.string.anniversaries)
            calendarId = createPredefinedCalendar(
                anniversaries,
                R.color.default_anniversaries_color,
                ANNIVERSARY_EVENT
            )
        }
        return calendarId
    }

    fun getRepeatableEventsFor(
        fromTS: Long,
        toTS: Long,
        eventId: Long = -1L,
        applyTypeFilter: Boolean = false,
        searchQuery: String = ""
    ): List<Event> = emptyList()

    fun updateIsTaskCompleted(event: Event) {
    }

    fun getRunningEventsOrTasks(): List<Event> {
        val ts = getNowSeconds()
        return eventsDB.getOneTimeEventsOrTasksFromTo(ts, ts).filter { it.type == TYPE_EVENT }
    }

    fun getEventsToExport(
        calendars: List<Long>,
        exportEvents: Boolean,
        exportTasks: Boolean,
        exportPastEntries: Boolean
    ): MutableList<Event> {
        if (!exportEvents) {
            return mutableListOf()
        }
        val currTS = getNowSeconds()
        return if (exportPastEntries) {
            eventsDB.getAllEventsWithCalendarIds(calendars).toMutableList()
        } else {
            eventsDB.getAllFutureEventsWithCalendarIds(currTS, calendars).toMutableList()
        }
    }

    fun getCalendarColors(): LongSparseArray<Int> {
        val calendarColors = LongSparseArray<Int>()
        context.calendarsDB.getCalendars().forEach {
            calendarColors.put(it.id!!, it.color)
        }

        return calendarColors
    }

    private fun handleFailure(failure: OmpResult.Failure, showToasts: Boolean) {
        if (failure.kind == OmpErrorKind.UNAUTHORIZED) {
            OmpSession.handleUnauthorized(context)
            return
        }
        if (showToasts) {
            showToast(OmpErrors.localizedMessage(context, failure))
        }
    }

    private fun showToast(message: String) {
        val appContext = context.applicationContext
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(appContext, message, Toast.LENGTH_LONG).show()
        }
    }
}
