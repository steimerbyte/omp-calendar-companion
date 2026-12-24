package com.steimerbyte.ompcalendar.ompweb

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

/** Speicher fuer Basis-URL, Benutzername und Sitzungscookie; in Tests durch eine Fake-Implementierung ersetzbar. */
interface OmpSessionStore {
    fun baseUrl(): String
    fun username(): String
    fun cookie(): String
    fun saveSession(baseUrl: String, username: String, cookie: String)
    fun updateCookie(cookie: String)
    fun clearCookie()
}

private data class HttpResult(
    val status: Int,
    val body: String,
    val error: IOException? = null,
    val sessionCookie: String? = null
)

class OmpWebApi internal constructor(
    private val store: OmpSessionStore,
    private val timeoutMs: Int = 10_000
) {
    constructor(context: Context) : this(OmpAndroidStorage(context.applicationContext))

    private val client = OkHttpClient.Builder()
        .connectTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
        .readTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    fun login(baseUrl: String, username: String, password: String): OmpResult<OmpUser> {
        val validation = OmpUrl.validateBaseUrl(baseUrl)
        if (validation != null) {
            return OmpResult.Failure(OmpErrorKind.BAD_REQUEST, validation)
        }
        val normalizedBase = OmpUrl.normalizeBaseUrl(baseUrl)
        val body = JSONObject()
        body.put("password", password)
        val trimmedUsername = username.trim()
        if (trimmedUsername.isNotEmpty()) {
            body.put("username", trimmedUsername)
        }
        val result = execute("POST", "$normalizedBase/api/web-access/login", body, sendAuth = false)
        if (result.error != null || result.status < 0) {
            return OmpResult.Failure(OmpErrorKind.NETWORK, LOGIN_NETWORK_MESSAGE)
        }
        if (result.status == 401) {
            return OmpResult.Failure(OmpErrorKind.UNAUTHORIZED, LOGIN_FAILED_MESSAGE)
        }
        if (result.status !in 200..299) {
            val failure = failureFrom(result)
            return OmpResult.Failure(failure.kind, failure.message)
        }
        val root = parseJsonObject(result.body)
            ?: return OmpResult.Failure(OmpErrorKind.SERVER, null)
        val userObj = root.optJSONObject("user")
        val serverUsername = nullableString(userObj, "username")?.takeIf { it.isNotBlank() }
            ?: trimmedUsername
        val isAdmin = userObj?.optBoolean("isAdmin", false) ?: false
        val cookie = result.sessionCookie
        if (cookie.isNullOrEmpty()) {
            return OmpResult.Failure(OmpErrorKind.SERVER, null)
        }
        store.saveSession(normalizedBase, serverUsername, cookie)
        return OmpResult.Ok(OmpUser(serverUsername, isAdmin))
    }

    fun logout() {
        val base = store.baseUrl()
        if (base.isNotEmpty() && store.cookie().isNotEmpty()) {
            try {
                execute("DELETE", "$base/api/web-access/login", null, sendAuth = true)
            } catch (_: Exception) {
            }
        }
        store.clearCookie()
    }

    fun getCalendar(): OmpResult<List<OmpEvent>> {
        if (store.baseUrl().isEmpty()) {
            return OmpResult.Failure(OmpErrorKind.BAD_REQUEST, "Keine omp-web-Adresse gespeichert.")
        }
        val result = request("GET", "/api/calendar")
        if (!isSuccess(result)) return failureFrom(result)
        val root = parseJsonObject(result.body)
            ?: return OmpResult.Failure(OmpErrorKind.SERVER, parseError(result.body))
        val array = root.optJSONArray("events")
            ?: return OmpResult.Failure(OmpErrorKind.SERVER, parseError(result.body))
        return OmpResult.Ok(parseEvents(array))
    }

    fun createEvent(input: OmpEventInput): OmpResult<OmpEvent> {
        val body = JSONObject()
        body.put("title", input.title.trim())
        body.put("start", input.start.trim())
        body.put("end", input.end.trim())
        body.put("allDay", input.allDay)
        val description = input.description?.trim()?.takeIf { it.isNotEmpty() }
        if (description != null) body.put("description", description)
        val location = input.location?.trim()?.takeIf { it.isNotEmpty() }
        if (location != null) body.put("location", location)
        body.put("color", OmpColors.normalizeServerColor(input.color))
        val result = request("POST", "/api/calendar", body)
        return parseEventResponse(result)
    }

    fun updateEvent(remoteId: String, input: OmpEventInput): OmpResult<OmpEvent> {
        val body = JSONObject()
        body.put("title", input.title.trim())
        body.put("start", input.start.trim())
        body.put("end", input.end.trim())
        body.put("allDay", input.allDay)
        val description = input.description?.trim()?.takeIf { it.isNotEmpty() }
        body.put("description", description ?: JSONObject.NULL)
        val location = input.location?.trim()?.takeIf { it.isNotEmpty() }
        body.put("location", location ?: JSONObject.NULL)
        body.put("color", OmpColors.normalizeServerColor(input.color))
        val path = "/api/calendar/" + URLEncoder.encode(remoteId, "UTF-8")
        val result = request("PATCH", path, body)
        return parseEventResponse(result)
    }

    fun deleteEvent(remoteId: String): OmpResult<Unit> {
        val path = "/api/calendar/" + URLEncoder.encode(remoteId, "UTF-8")
        val result = request("DELETE", path)
        if (!isSuccess(result)) return failureFrom(result)
        return OmpResult.Ok(Unit)
    }

    fun importIcs(ics: String, apply: Boolean): OmpResult<OmpImportResult> {
        val body = JSONObject()
        body.put("ics", ics)
        body.put("apply", apply)
        val result = request("POST", "/api/calendar/import", body)
        if (!isSuccess(result)) return failureFrom(result)
        val root = parseJsonObject(result.body)
            ?: return OmpResult.Failure(OmpErrorKind.SERVER, parseError(result.body))
        val applied = root.optBoolean("applied", false)
        val events = root.optJSONArray("events")?.let { parseEvents(it) } ?: emptyList()
        val report = parseImportReport(root.optJSONObject("report"))
        return OmpResult.Ok(OmpImportResult(applied, events, report))
    }

    /** `null` = gueltig, sonst deutscher Fehlertext. */
    fun validateBaseUrl(raw: String): String? = OmpUrl.validateBaseUrl(raw)

    private fun isSuccess(result: HttpResult): Boolean =
        result.error == null && result.status in 200..299

    private fun failureFrom(result: HttpResult): OmpResult.Failure {
        if (result.error != null || result.status < 0) {
            return OmpResult.Failure(OmpErrorKind.NETWORK, null)
        }
        val kind = when (result.status) {
            401 -> OmpErrorKind.UNAUTHORIZED
            403 -> OmpErrorKind.FORBIDDEN
            400 -> OmpErrorKind.BAD_REQUEST
            404 -> OmpErrorKind.NOT_FOUND
            413 -> OmpErrorKind.TOO_LARGE
            in 500..599 -> OmpErrorKind.SERVER
            in 400..499 -> OmpErrorKind.BAD_REQUEST
            else -> OmpErrorKind.SERVER
        }
        return OmpResult.Failure(kind, parseError(result.body))
    }

    private fun request(method: String, path: String, jsonBody: JSONObject? = null): HttpResult {
        val base = store.baseUrl().trimEnd('/')
        if (base.isEmpty()) {
            return HttpResult(-1, "", IOException("Keine Basis-URL"), null)
        }
        return execute(method, base + path, jsonBody, sendAuth = true)
    }

    private fun execute(method: String, fullUrl: String, jsonBody: JSONObject?, sendAuth: Boolean): HttpResult {
        return try {
            val builder = Request.Builder()
                .url(fullUrl)
                .header("Accept", "application/json")
            if (sendAuth) {
                val cookie = store.cookie()
                if (cookie.isNotEmpty()) {
                    builder.header("Cookie", "omp_session=$cookie")
                }
            }
            val body = if (jsonBody != null) {
                jsonBody.toString().toByteArray(StandardCharsets.UTF_8)
                    .toRequestBody("application/json; charset=utf-8".toMediaType())
            } else {
                null
            }
            builder.method(method, body)
            client.newCall(builder.build()).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                var newest: String? = null
                for (header in response.headers("Set-Cookie")) {
                    val parsed = parseSessionCookie(header) ?: continue
                    if (parsed.isNotEmpty()) {
                        newest = parsed
                    }
                }
                if (newest != null) {
                    store.updateCookie(newest)
                }
                HttpResult(response.code, responseBody, null, newest)
            }
        } catch (e: IOException) {
            HttpResult(-1, "", e, null)
        } catch (e: Exception) {
            HttpResult(-1, "", IOException(e), null)
        }
    }

    private fun parseSessionCookie(header: String): String? {
        val match = SESSION_COOKIE_PATTERN.find(header) ?: return null
        return match.groupValues[1].trim().ifEmpty { null }
    }

    private fun parseEventResponse(result: HttpResult): OmpResult<OmpEvent> {
        if (!isSuccess(result)) return failureFrom(result)
        val root = parseJsonObject(result.body)
            ?: return OmpResult.Failure(OmpErrorKind.SERVER, parseError(result.body))
        val eventObj = root.optJSONObject("event")
            ?: return OmpResult.Failure(OmpErrorKind.SERVER, parseError(result.body))
        return OmpResult.Ok(parseEvent(eventObj))
    }

    private fun parseEvents(array: JSONArray): List<OmpEvent> {
        val events = ArrayList<OmpEvent>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            events.add(parseEvent(obj))
        }
        return events
    }

    private fun parseEvent(obj: JSONObject): OmpEvent = OmpEvent(
        id = nullableString(obj, "id").orEmpty(),
        title = nullableString(obj, "title").orEmpty(),
        start = nullableString(obj, "start").orEmpty(),
        end = nullableString(obj, "end").orEmpty(),
        allDay = obj.optBoolean("allDay", false),
        description = nullableString(obj, "description"),
        location = nullableString(obj, "location"),
        color = nullableString(obj, "color")
    )

    private fun parseImportReport(obj: JSONObject?): OmpImportReport {
        if (obj == null) {
            return OmpImportReport(
                imported = 0,
                skipped = emptyList(),
                ignored = OmpImportIgnored(0, 0, 0, 0, 0, 0, 0, 0, 0),
                unexpandedRecurrences = 0,
                warnings = emptyList()
            )
        }
        val skipped = ArrayList<OmpImportSkipped>()
        val skippedArray = obj.optJSONArray("skipped")
        if (skippedArray != null) {
            for (i in 0 until skippedArray.length()) {
                val entry = skippedArray.optJSONObject(i) ?: continue
                skipped.add(
                    OmpImportSkipped(
                        reason = nullableString(entry, "reason").orEmpty(),
                        detail = nullableString(entry, "detail").orEmpty()
                    )
                )
            }
        }
        val ignoredObj = obj.optJSONObject("ignored")
        val ignored = OmpImportIgnored(
            alarms = ignoredObj?.optInt("alarms", 0) ?: 0,
            attendees = ignoredObj?.optInt("attendees", 0) ?: 0,
            categories = ignoredObj?.optInt("categories", 0) ?: 0,
            organizers = ignoredObj?.optInt("organizers", 0) ?: 0,
            urls = ignoredObj?.optInt("urls", 0) ?: 0,
            statuses = ignoredObj?.optInt("statuses", 0) ?: 0,
            transparencies = ignoredObj?.optInt("transparencies", 0) ?: 0,
            timezones = ignoredObj?.optInt("timezones", 0) ?: 0,
            otherComponents = ignoredObj?.optInt("otherComponents", 0) ?: 0
        )
        val warnings = ArrayList<String>()
        val warningsArray = obj.optJSONArray("warnings")
        if (warningsArray != null) {
            for (i in 0 until warningsArray.length()) {
                val value = warningsArray.opt(i)
                if (value is String) warnings.add(value)
            }
        }
        return OmpImportReport(
            imported = obj.optInt("imported", 0),
            skipped = skipped,
            ignored = ignored,
            unexpandedRecurrences = obj.optInt("unexpandedRecurrences", 0),
            warnings = warnings
        )
    }

    private fun parseJsonObject(body: String): JSONObject? = try {
        if (body.isBlank()) null else JSONObject(body)
    } catch (_: Exception) {
        null
    }

    private fun parseError(body: String): String? {
        val obj = parseJsonObject(body) ?: return null
        return nullableString(obj, "error")?.takeIf { it.isNotBlank() }
    }

    private fun nullableString(obj: JSONObject?, key: String): String? {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return null
        val value = obj.opt(key)
        return if (value is String) value else null
    }

    companion object {
        private val SESSION_COOKIE_PATTERN = Regex("(?:^|[;,\\s])omp_session=([^;,\\s]+)")
        private const val LOGIN_FAILED_MESSAGE =
            "Anmeldung fehlgeschlagen. Prüfen Sie das Passwort und versuchen Sie es erneut."
        private const val LOGIN_NETWORK_MESSAGE =
            "omp-web ist nicht erreichbar. Prüfen Sie die Adresse und die Verbindung."
    }
}
