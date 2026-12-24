package com.steimerbyte.ompcalendar.ompweb

sealed class OmpResult<out T> {
    data class Ok<T>(val value: T) : OmpResult<T>()
    data class Failure(val kind: OmpErrorKind, val message: String? = null) : OmpResult<Nothing>()
}

enum class OmpErrorKind { UNAUTHORIZED, FORBIDDEN, BAD_REQUEST, TOO_LARGE, NOT_FOUND, SERVER, NETWORK }

data class OmpUser(val username: String, val isAdmin: Boolean)

data class OmpEvent(
    val id: String,
    val title: String,
    val start: String,
    val end: String,
    val allDay: Boolean,
    val description: String?,
    val location: String?,
    val color: String?
)

data class OmpEventInput(
    val title: String,
    val start: String,
    val end: String,
    val allDay: Boolean,
    val description: String?,
    val location: String?,
    val color: String?
)

data class OmpImportSkipped(val reason: String, val detail: String)

data class OmpImportIgnored(
    val alarms: Int,
    val attendees: Int,
    val categories: Int,
    val organizers: Int,
    val urls: Int,
    val statuses: Int,
    val transparencies: Int,
    val timezones: Int,
    val otherComponents: Int
)

data class OmpImportReport(
    val imported: Int,
    val skipped: List<OmpImportSkipped>,
    val ignored: OmpImportIgnored,
    val unexpandedRecurrences: Int,
    val warnings: List<String>
)

data class OmpImportResult(
    val applied: Boolean,
    val events: List<OmpEvent>,
    val report: OmpImportReport
)
