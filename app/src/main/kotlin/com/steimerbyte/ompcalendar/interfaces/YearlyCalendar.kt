package com.steimerbyte.ompcalendar.interfaces

import android.util.SparseArray
import com.steimerbyte.ompcalendar.models.DayYearly

interface YearlyCalendar {
    fun updateYearlyCalendar(events: SparseArray<ArrayList<DayYearly>>, hashCode: Int)
}
