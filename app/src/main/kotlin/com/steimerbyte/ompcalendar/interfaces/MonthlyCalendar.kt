package com.steimerbyte.ompcalendar.interfaces

import android.content.Context
import com.steimerbyte.ompcalendar.models.DayMonthly
import org.joda.time.DateTime

interface MonthlyCalendar {
    fun updateMonthlyCalendar(context: Context, month: String, days: ArrayList<DayMonthly>, checkedEvents: Boolean, currTargetDate: DateTime)
}
