package com.steimerbyte.ompcalendar.models

data class HolidayMetadata(
    val version: String,
    val countries: List<HolidayInfo>
)
