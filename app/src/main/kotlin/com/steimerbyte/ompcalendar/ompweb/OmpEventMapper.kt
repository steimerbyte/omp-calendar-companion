package com.steimerbyte.ompcalendar.ompweb

import com.steimerbyte.ompcalendar.helpers.FLAG_ALL_DAY
import com.steimerbyte.ompcalendar.helpers.LOCAL_CALENDAR_ID
import com.steimerbyte.ompcalendar.helpers.REMINDER_OFF
import com.steimerbyte.ompcalendar.helpers.SOURCE_OMP_CALENDAR
import com.steimerbyte.ompcalendar.helpers.TYPE_EVENT
import com.steimerbyte.ompcalendar.models.Event
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

enum class OmpValidationError {
    EMPTY_TITLE,
    INVALID_START,
    INVALID_END,
    END_BEFORE_START,
    END_NOT_AFTER_START
}

object OmpEventMapper {
    private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm")
        .withResolverStyle(ResolverStyle.STRICT)
    private val DATE_PATTERN = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val DATE_TIME_PATTERN = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}$")

    const val MAX_TITLE_LENGTH = 300
    const val MAX_TEXT_LENGTH = 4000

    /**
     * Server-Termin -> lokaler Cache-Event. Zeitstrings sind lokale Wandzeit
     * des Geraets; Ganztags-Enden sind inklusiv und werden als 12:00 des
     * letzten Tages gespeichert (Konvention aus EventActivity).
     */
    fun fromServer(event: OmpEvent, localId: Long? = null): Event {
        val zone = ZoneId.systemDefault()
        val startTS: Long
        val endTS: Long
        if (event.allDay) {
            startTS = LocalDate.parse(event.start).atStartOfDay(zone).toEpochSecond()
            endTS = LocalDate.parse(event.end).atTime(12, 0).atZone(zone).toEpochSecond()
        } else {
            startTS = LocalDateTime.parse(event.start, DATE_TIME_FORMAT).atZone(zone).toEpochSecond()
            endTS = LocalDateTime.parse(event.end, DATE_TIME_FORMAT).atZone(zone).toEpochSecond()
        }
        return Event(
            id = localId,
            startTS = startTS,
            endTS = endTS,
            title = event.title,
            location = event.location ?: "",
            description = event.description ?: "",
            reminder1Minutes = REMINDER_OFF,
            reminder2Minutes = REMINDER_OFF,
            reminder3Minutes = REMINDER_OFF,
            repeatInterval = 0,
            repeatRule = 0,
            repeatLimit = 0L,
            attendees = emptyList(),
            importId = "",
            timeZone = "",
            flags = if (event.allDay) FLAG_ALL_DAY else 0,
            calendarId = LOCAL_CALENDAR_ID,
            source = SOURCE_OMP_CALENDAR,
            color = OmpColors.fromServer(event.color),
            type = TYPE_EVENT,
            remoteId = event.id
        )
    }

    /** Lokaler Event -> API-Eingabe. Ganztags-Enden werden inklusiv abgeleitet. */
    fun toInput(event: Event): OmpEventInput {
        val allDay = event.getIsAllDay()
        val zone = ZoneId.systemDefault()
        val startInstant = Instant.ofEpochSecond(event.startTS).atZone(zone)
        val endInstant = Instant.ofEpochSecond(event.endTS).atZone(zone)
        val start = if (allDay) {
            startInstant.toLocalDate().toString()
        } else {
            startInstant.toLocalDateTime().format(DATE_TIME_FORMAT)
        }
        val end = if (allDay) {
            endInstant.toLocalDate().toString()
        } else {
            endInstant.toLocalDateTime().format(DATE_TIME_FORMAT)
        }
        return OmpEventInput(
            title = event.title.trim().take(MAX_TITLE_LENGTH),
            start = start,
            end = end,
            allDay = allDay,
            description = event.description.trim().take(MAX_TEXT_LENGTH).ifEmpty { null },
            location = event.location.trim().take(MAX_TEXT_LENGTH).ifEmpty { null },
            color = OmpColors.toServer(event.color)
        )
    }

    fun validationError(input: OmpEventInput): OmpValidationError? {
        if (input.title.trim().isEmpty()) return OmpValidationError.EMPTY_TITLE
        val start = input.start.trim()
        val end = input.end.trim()
        if (input.allDay) {
            if (!isValidDate(start)) return OmpValidationError.INVALID_START
            if (!isValidDate(end)) return OmpValidationError.INVALID_END
            if (end < start) return OmpValidationError.END_BEFORE_START
        } else {
            if (!isValidDateTime(start)) return OmpValidationError.INVALID_START
            if (!isValidDateTime(end)) return OmpValidationError.INVALID_END
            if (end <= start) return OmpValidationError.END_NOT_AFTER_START
        }
        return null
    }

    fun validate(input: OmpEventInput): Boolean = validationError(input) == null

    fun isValidDate(value: String): Boolean {
        if (!DATE_PATTERN.matches(value)) return false
        return runCatching { LocalDate.parse(value) }.isSuccess
    }

    fun isValidDateTime(value: String): Boolean {
        if (!DATE_TIME_PATTERN.matches(value)) return false
        return runCatching { LocalDateTime.parse(value, DATE_TIME_FORMAT) }.isSuccess
    }
}
