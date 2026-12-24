package com.steimerbyte.ompcalendar.ompweb

import com.steimerbyte.ompcalendar.helpers.FLAG_ALL_DAY
import com.steimerbyte.ompcalendar.helpers.LOCAL_CALENDAR_ID
import com.steimerbyte.ompcalendar.helpers.REMINDER_OFF
import com.steimerbyte.ompcalendar.helpers.SOURCE_OMP_CALENDAR
import com.steimerbyte.ompcalendar.helpers.TYPE_EVENT
import com.steimerbyte.ompcalendar.models.Event
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

class OmpEventMapperTest {
    private lateinit var originalTimeZone: TimeZone

    @Before
    fun setUp() {
        originalTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalTimeZone)
    }

    private fun serverEvent(
        id: String = "id-1",
        title: String = "Titel",
        start: String = "2026-03-14T15:00",
        end: String = "2026-03-14T16:30",
        allDay: Boolean = false,
        description: String? = "Notiz",
        location: String? = "Ort",
        color: String? = "#ff0000"
    ) = OmpEvent(id, title, start, end, allDay, description, location, color)

    private fun epoch(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0): Long =
        LocalDateTime.of(y, m, d, h, min).atZone(ZoneId.systemDefault()).toEpochSecond()

    @Test
    fun timedRoundtripKeepsLocalWallTime() {
        val mapped = OmpEventMapper.fromServer(serverEvent(), localId = 42L)
        assertEquals(42L, mapped.id)
        assertEquals("id-1", mapped.remoteId)
        assertEquals("Titel", mapped.title)
        assertEquals("Notiz", mapped.description)
        assertEquals("Ort", mapped.location)
        assertEquals(epoch(2026, 3, 14, 15, 0), mapped.startTS)
        assertEquals(epoch(2026, 3, 14, 16, 30), mapped.endTS)
        assertEquals(0, mapped.flags and FLAG_ALL_DAY)
        assertEquals(0xFFFF0000.toInt(), mapped.color)
        assertEquals(TYPE_EVENT, mapped.type)
        assertEquals(LOCAL_CALENDAR_ID, mapped.calendarId)
        assertEquals(SOURCE_OMP_CALENDAR, mapped.source)
        assertEquals(0, mapped.repeatInterval)
        assertEquals(REMINDER_OFF, mapped.reminder1Minutes)
        assertEquals(REMINDER_OFF, mapped.reminder2Minutes)
        assertEquals(REMINDER_OFF, mapped.reminder3Minutes)
        assertTrue(mapped.attendees.isEmpty())

        val input = OmpEventMapper.toInput(mapped)
        assertEquals("Titel", input.title)
        assertEquals("2026-03-14T15:00", input.start)
        assertEquals("2026-03-14T16:30", input.end)
        assertEquals(false, input.allDay)
        assertEquals("Notiz", input.description)
        assertEquals("Ort", input.location)
        assertEquals("#ff0000", input.color)
        assertNull(OmpEventMapper.validationError(input))
    }

    @Test
    fun overnightTimedEventRoundtrips() {
        val mapped = OmpEventMapper.fromServer(
            serverEvent(start = "2026-03-14T22:00", end = "2026-03-15T01:30")
        )
        val input = OmpEventMapper.toInput(mapped)
        assertEquals("2026-03-14T22:00", input.start)
        assertEquals("2026-03-15T01:30", input.end)
        assertTrue(mapped.endTS > mapped.startTS)
        assertNull(OmpEventMapper.validationError(input))
    }

    @Test
    fun allDayMapsToMidnightAndNoonOfInclusiveEnd() {
        val mapped = OmpEventMapper.fromServer(
            serverEvent(start = "2026-03-14", end = "2026-03-15", allDay = true)
        )
        assertEquals(epoch(2026, 3, 14, 0, 0), mapped.startTS)
        assertEquals(epoch(2026, 3, 15, 12, 0), mapped.endTS)
        assertEquals(FLAG_ALL_DAY, mapped.flags and FLAG_ALL_DAY)
        assertTrue(mapped.getIsAllDay())

        val input = OmpEventMapper.toInput(mapped)
        assertEquals("2026-03-14", input.start)
        assertEquals("2026-03-15", input.end)
        assertTrue(input.allDay)
        assertNull(OmpEventMapper.validationError(input))
    }

    @Test
    fun allDayInclusiveEndAcrossMonthAndYear() {
        val month = OmpEventMapper.fromServer(
            serverEvent(start = "2026-01-31", end = "2026-02-01", allDay = true)
        )
        assertEquals("2026-01-31", OmpEventMapper.toInput(month).start)
        assertEquals("2026-02-01", OmpEventMapper.toInput(month).end)

        val year = OmpEventMapper.fromServer(
            serverEvent(start = "2026-12-31", end = "2027-01-02", allDay = true)
        )
        assertEquals(epoch(2026, 12, 31, 0, 0), year.startTS)
        assertEquals(epoch(2027, 1, 2, 12, 0), year.endTS)
        val input = OmpEventMapper.toInput(year)
        assertEquals("2026-12-31", input.start)
        assertEquals("2027-01-02", input.end)
        assertNull(OmpEventMapper.validationError(input))
    }

    @Test
    fun singleDayAllDayEventIsValid() {
        val mapped = OmpEventMapper.fromServer(
            serverEvent(start = "2026-03-14", end = "2026-03-14", allDay = true)
        )
        assertEquals(epoch(2026, 3, 14, 0, 0), mapped.startTS)
        assertEquals(epoch(2026, 3, 14, 12, 0), mapped.endTS)
        val input = OmpEventMapper.toInput(mapped)
        assertEquals("2026-03-14", input.start)
        assertEquals("2026-03-14", input.end)
        assertNull(OmpEventMapper.validationError(input))
    }

    @Test
    fun allDayEventConvertedToTimedUsesDateTimes() {
        val event = Event(
            id = 1L,
            startTS = epoch(2026, 3, 14, 10, 0),
            endTS = epoch(2026, 3, 14, 11, 15),
            title = "Termin",
            flags = 0,
            color = OmpColors.ACCENT,
            remoteId = "id-1"
        )
        val input = OmpEventMapper.toInput(event)
        assertEquals(false, input.allDay)
        assertEquals("2026-03-14T10:00", input.start)
        assertEquals("2026-03-14T11:15", input.end)
        assertNull(OmpEventMapper.validationError(input))
    }

    @Test
    fun emptyFieldsBecomeNullAndTitleIsTrimmed() {
        val input = OmpEventMapper.toInput(
            Event(
                id = 1L,
                startTS = epoch(2026, 3, 14, 10, 0),
                endTS = epoch(2026, 3, 14, 11, 0),
                title = "  Titel  ",
                description = "   ",
                location = "\n\t",
                color = 0,
                remoteId = "id"
            )
        )
        assertEquals("Titel", input.title)
        assertNull(input.description)
        assertNull(input.location)
        assertEquals("accent", input.color)
    }

    @Test
    fun serverNullFieldsBecomeEmptyStringsAndUnknownColorFallsBack() {
        val mapped = OmpEventMapper.fromServer(
            serverEvent(description = null, location = null, color = null)
        )
        assertEquals("", mapped.description)
        assertEquals("", mapped.location)
        assertEquals(OmpColors.ACCENT, mapped.color)

        val unknown = OmpEventMapper.fromServer(serverEvent(color = "chartreuse"))
        assertEquals(OmpColors.ACCENT, unknown.color)
    }

    @Test
    fun colorMappingUsesPresetNamesAndHex() {
        val success = OmpEventMapper.fromServer(serverEvent(color = "success"))
        assertEquals(OmpColors.SUCCESS, success.color)
        assertEquals("success", OmpEventMapper.toInput(success).color)

        val custom = OmpEventMapper.fromServer(serverEvent(color = "#AbC"))
        assertEquals(0xFFAABBCC.toInt(), custom.color)
        assertEquals("#aabbcc", OmpEventMapper.toInput(custom).color)
    }

    @Test
    fun validationRejectsEmptyTitle() {
        val input = OmpEventInput("   ", "2026-03-14T10:00", "2026-03-14T11:00", false, null, null, "accent")
        assertEquals(OmpValidationError.EMPTY_TITLE, OmpEventMapper.validationError(input))
    }

    @Test
    fun validationChecksOrderingForTimedAndAllDay() {
        val timedBefore = OmpEventInput("T", "2026-03-14T11:00", "2026-03-14T10:00", false, null, null, null)
        assertEquals(OmpValidationError.END_NOT_AFTER_START, OmpEventMapper.validationError(timedBefore))

        val timedEqual = OmpEventInput("T", "2026-03-14T10:00", "2026-03-14T10:00", false, null, null, null)
        assertEquals(OmpValidationError.END_NOT_AFTER_START, OmpEventMapper.validationError(timedEqual))

        val allDayBefore = OmpEventInput("T", "2026-03-15", "2026-03-14", true, null, null, null)
        assertEquals(OmpValidationError.END_BEFORE_START, OmpEventMapper.validationError(allDayBefore))
    }

    @Test
    fun validationRejectsMalformedDatesAndTimes() {
        val badDate = OmpEventInput("T", "2026-02-30", "2026-03-01", true, null, null, null)
        assertEquals(OmpValidationError.INVALID_START, OmpEventMapper.validationError(badDate))

        val badTime = OmpEventInput("T", "2026-03-14T24:00", "2026-03-15T01:00", false, null, null, null)
        assertEquals(OmpValidationError.INVALID_START, OmpEventMapper.validationError(badTime))

        val badEnd = OmpEventInput("T", "2026-03-14T10:00", "14.03.2026 11:00", false, null, null, null)
        assertEquals(OmpValidationError.INVALID_END, OmpEventMapper.validationError(badEnd))
    }

    @Test
    fun validationAcceptsValidInputs() {
        assertTrue(
            OmpEventMapper.validate(
                OmpEventInput("T", "2026-03-14T10:00", "2026-03-14T10:01", false, null, null, null)
            )
        )
        assertTrue(
            OmpEventMapper.validate(
                OmpEventInput("T", "2026-03-14", "2026-03-14", true, null, null, null)
            )
        )
        assertNotNull(OmpEventMapper.validationError(
            OmpEventInput("", "2026-03-14", "2026-03-14", true, null, null, null)
        ))
    }

    @Test
    fun longTextFieldLimitsAreApplied() {
        val longTitle = "x".repeat(400)
        val longText = "y".repeat(5000)
        val event = Event(
            id = 1L,
            startTS = epoch(2026, 3, 14, 10, 0),
            endTS = epoch(2026, 3, 14, 11, 0),
            title = longTitle,
            description = longText,
            location = longText,
            color = OmpColors.ACCENT
        )
        val input = OmpEventMapper.toInput(event)
        assertEquals(300, input.title.length)
        assertEquals(4000, input.description!!.length)
        assertEquals(4000, input.location!!.length)
    }

    @Test
    fun fromServerParsesInstant() {
        val mapped = OmpEventMapper.fromServer(serverEvent(start = "2026-10-25T02:30", end = "2026-10-25T03:30"))
        val start = Instant.ofEpochSecond(mapped.startTS).atZone(ZoneId.systemDefault())
        assertEquals(LocalDateTime.of(2026, 10, 25, 2, 30), start.toLocalDateTime())
    }
}
