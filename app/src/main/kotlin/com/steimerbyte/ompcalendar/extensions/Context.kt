package com.steimerbyte.ompcalendar.extensions

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.print.PrintHelper
import com.steimerbyte.ompcalendar.R
import com.steimerbyte.ompcalendar.activities.EventActivity
import com.steimerbyte.ompcalendar.databases.EventsDatabase
import com.steimerbyte.ompcalendar.helpers.Config
import com.steimerbyte.ompcalendar.helpers.DEFAULT_START_TIME_CURRENT_TIME
import com.steimerbyte.ompcalendar.helpers.DEFAULT_START_TIME_NEXT_FULL_HOUR
import com.steimerbyte.ompcalendar.helpers.EVENT_ID
import com.steimerbyte.ompcalendar.helpers.EVENT_OCCURRENCE_TS
import com.steimerbyte.ompcalendar.helpers.EventsHelper
import com.steimerbyte.ompcalendar.helpers.Formatter
import com.steimerbyte.ompcalendar.helpers.IS_TASK_COMPLETED
import com.steimerbyte.ompcalendar.helpers.NEW_EVENT_START_TS
import com.steimerbyte.ompcalendar.helpers.getActivityToOpen
import com.steimerbyte.ompcalendar.helpers.getNowSeconds
import com.steimerbyte.ompcalendar.helpers.isWeekend
import com.steimerbyte.ompcalendar.interfaces.CalendarsDao
import com.steimerbyte.ompcalendar.interfaces.EventsDao
import com.steimerbyte.ompcalendar.models.Event
import com.steimerbyte.ompcalendar.models.ListEvent
import com.steimerbyte.ompcalendar.models.ListItem
import com.steimerbyte.ompcalendar.models.ListSectionDay
import com.steimerbyte.ompcalendar.models.ListSectionMonth
import org.joda.time.DateTime
import org.joda.time.DateTimeConstants
import org.joda.time.Days
import java.util.Calendar
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

val Context.config: Config get() = Config.newInstance(applicationContext)
val Context.eventsDB: EventsDao get() = EventsDatabase.getInstance(applicationContext).EventsDao()
val Context.calendarsDB: CalendarsDao
    get() = EventsDatabase.getInstance(applicationContext).CalendarsDao()
val Context.eventsHelper: EventsHelper get() = EventsHelper(this)

// if the default event start time is set to "Next full hour" and the event is created before midnight, it could change the day
fun Context.launchNewEventIntent(
    dayCode: String = Formatter.getTodayCode(),
    allowChangingDay: Boolean = false
) {
    Intent(applicationContext, EventActivity::class.java).apply {
        putExtra(NEW_EVENT_START_TS, getNewEventTimestampFromCode(dayCode, allowChangingDay))
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(this)
    }
}

fun Context.getNewEventTimestampFromCode(dayCode: String, allowChangingDay: Boolean = false): Long {
    val calendar = Calendar.getInstance()
    val defaultStartTime = config.defaultStartTime
    val currHour = calendar.get(Calendar.HOUR_OF_DAY)
    var dateTime = Formatter.getLocalDateTimeFromCode(dayCode).withHourOfDay(currHour)
    var newDateTime =
        dateTime.plusHours(1).withMinuteOfHour(0).withSecondOfMinute(0).withMillisOfSecond(0)
    if (!allowChangingDay && dateTime.dayOfMonth() != newDateTime.dayOfMonth()) {
        newDateTime = newDateTime.minusDays(1)
    }

    return when (defaultStartTime) {
        DEFAULT_START_TIME_CURRENT_TIME -> {
            val currMinutes = calendar.get(Calendar.MINUTE)
            dateTime.withMinuteOfHour(currMinutes).seconds()
        }

        DEFAULT_START_TIME_NEXT_FULL_HOUR -> newDateTime.seconds()
        else -> {
            val hours = defaultStartTime / 60
            val minutes = defaultStartTime % 60
            dateTime = Formatter.getLocalDateTimeFromCode(dayCode).withHourOfDay(hours)
                .withMinuteOfHour(minutes)
            newDateTime = dateTime

            // make sure the date doesn't change
            newDateTime.withDate(dateTime.year, dateTime.monthOfYear, dateTime.dayOfMonth).seconds()
        }
    }
}

fun Context.getEventListItems(
    events: List<Event>,
    addSectionDays: Boolean = true,
    addSectionMonths: Boolean = true
): ArrayList<ListItem> {
    val listItems = ArrayList<ListItem>(events.size)
    val replaceDescription = config.replaceDescription

    // move all-day events in front of others
    val sorted = events.sortedWith(compareBy<Event> {
        if (it.getIsAllDay()) {
            Formatter.getDayStartTS(Formatter.getDayCodeFromTS(it.startTS)) - 1
        } else {
            it.startTS
        }
    }.thenBy {
        if (it.getIsAllDay()) {
            Formatter.getDayEndTS(Formatter.getDayCodeFromTS(it.endTS))
        } else {
            it.endTS
        }
    }.thenBy { it.title }.thenBy { if (replaceDescription) it.location else it.description })

    var prevCode = ""
    var prevMonthLabel = ""
    val now = getNowSeconds()
    val todayCode = Formatter.getDayCodeFromTS(now)

    sorted.forEach {
        val code = Formatter.getDayCodeFromTS(it.startTS)
        if (addSectionMonths) {
            val monthLabel = Formatter.getLongMonthYear(this, code)
            if (monthLabel != prevMonthLabel) {
                val listSectionMonth = ListSectionMonth(monthLabel)
                listItems.add(listSectionMonth)
                prevMonthLabel = monthLabel
            }
        }

        if (code != prevCode && addSectionDays) {
            val day = Formatter.getDateDayTitle(code)
            val isToday = code == todayCode
            val listSectionDay = ListSectionDay(day, code, isToday, !isToday && it.startTS < now)
            listItems.add(listSectionDay)
            prevCode = code
        }

        val listEvent =
            ListEvent(
                it.id!!,
                it.startTS,
                it.endTS,
                it.title,
                it.description,
                it.getIsAllDay(),
                it.color,
                it.location,
                it.isPastEvent,
                it.repeatInterval > 0,
                it.isTask(),
                it.isTaskCompleted(),
                it.isAttendeeInviteDeclined(),
                it.isEventCanceled()
            )
        listItems.add(listEvent)
    }
    return listItems
}

fun Context.getWeeklyViewItemHeight(): Float {
    val defaultHeight = resources.getDimension(R.dimen.weekly_view_row_height)
    val multiplier = config.weeklyViewItemHeightMultiplier
    return defaultHeight * multiplier
}

fun Context.printBitmap(bitmap: Bitmap) {
    val printHelper = PrintHelper(this)
    printHelper.scaleMode = PrintHelper.SCALE_MODE_FIT
    printHelper.orientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    printHelper.printBitmap(getString(R.string.app_name), bitmap)
}

fun Context.editEvent(event: ListEvent) {
    Intent(this, getActivityToOpen(event.isTask)).apply {
        putExtra(EVENT_ID, event.id)
        putExtra(EVENT_OCCURRENCE_TS, event.startTS)
        putExtra(IS_TASK_COMPLETED, event.isTaskCompleted)
        startActivity(this)
    }
}

fun Context.getFirstDayOfWeek(date: DateTime): String {
    return getFirstDayOfWeekDt(date).toString()
}

fun Context.getFirstDayOfWeekDt(date: DateTime): DateTime {
    val today = date.withTimeAtStartOfDay()
    var currentDate = today
    if (!config.startWeekWithCurrentDay) {
        val firstDayOfWeek = config.firstDayOfWeek
        val currentDayOfWeek = currentDate.dayOfWeek

        if (currentDayOfWeek != firstDayOfWeek) {
            // Joda-time's weeks always starts on Monday but user preferred firstDayOfWeek could be any week day
            if (firstDayOfWeek < currentDayOfWeek) {
                currentDate = currentDate.withDayOfWeek(firstDayOfWeek)
            } else {
                currentDate = currentDate.minusWeeks(1).withDayOfWeek(firstDayOfWeek)
            }

            // moving start of the week according to the weeklyViewDays setting
            if (config.weeklyViewDays < 7) {
                val diff = Days.daysBetween(currentDate, today).days.absoluteValue
                // integer division first to get a starting day of the screen
                val daysToMove = (diff / config.weeklyViewDays) * config.weeklyViewDays
                currentDate = currentDate.plusDays(daysToMove)
            }
        }
    }
    return currentDate
}

fun <T> Context.withFirstDayOfWeekToFront(weekItems: Collection<T>): ArrayList<T> {
    val firstDayOfWeek = config.firstDayOfWeek
    if (firstDayOfWeek == DateTimeConstants.MONDAY) {
        return ArrayList(weekItems)
    }

    val firstDayOfWeekIndex = config.firstDayOfWeek - 1
    return ArrayList(weekItems.drop(firstDayOfWeekIndex) + weekItems.take(firstDayOfWeekIndex))
}

fun Context.getProperDayIndexInWeek(date: DateTime): Int {
    val firstDayOfWeek = config.firstDayOfWeek
    val dayOfWeek = date.dayOfWeek
    val dayIndex = if (dayOfWeek >= firstDayOfWeek) {
        dayOfWeek - firstDayOfWeek
    } else {
        dayOfWeek + (7 - firstDayOfWeek)
    }

    return dayIndex
}

fun Context.isWeekendIndex(dayIndex: Int): Boolean {
    val firstDayOfWeek = config.firstDayOfWeek
    val shiftedIndex = (dayIndex + firstDayOfWeek) % 7
    val dayOfWeek = if (shiftedIndex == 0) {
        DateTimeConstants.SUNDAY
    } else {
        shiftedIndex
    }

    return isWeekend(dayOfWeek)
}

/**
 * Returns the width of the week number text.
 */
fun Context.getWeekNumberWidth(): Int {
    return if (config.showWeekNumbers) {
        val factor = 2.5f
        (resources.getDimensionPixelSize(
            org.fossify.commons.R.dimen.smaller_text_size
        ) * factor).roundToInt()
    } else {
        0
    }
}
