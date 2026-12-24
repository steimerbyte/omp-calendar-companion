package com.steimerbyte.ompcalendar.extensions

import com.steimerbyte.ompcalendar.helpers.MONTH
import com.steimerbyte.ompcalendar.helpers.WEEK
import com.steimerbyte.ompcalendar.helpers.YEAR

fun Int.isXWeeklyRepetition() = this != 0 && this % WEEK == 0

fun Int.isXMonthlyRepetition() = this != 0 && this % MONTH == 0

fun Int.isXYearlyRepetition() = this != 0 && this % YEAR == 0
