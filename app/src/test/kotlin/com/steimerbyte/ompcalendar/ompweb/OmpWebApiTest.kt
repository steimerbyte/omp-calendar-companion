package com.steimerbyte.ompcalendar.ompweb

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.Collections

class OmpWebApiTest {
    private data class CapturedRequest(
        val method: String,
        val uri: String,
        val headers: Map<String, String>,
        val body: String
    )

    private class FakeStore(
        var baseUrlValue: String = "",
        var usernameValue: String = "",
        var cookieValue: String = ""
    ) : OmpSessionStore {
        override fun baseUrl(): String = baseUrlValue
        override fun username(): String = usernameValue
        override fun cookie(): String = cookieValue
        override fun saveSession(baseUrl: String, username: String, cookie: String) {
            baseUrlValue = baseUrl
            usernameValue = username
            cookieValue = cookie
        }
        override fun updateCookie(cookie: String) {
            cookieValue = cookie
        }
        override fun clearCookie() {
            cookieValue = ""
        }
    }

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private val requests = Collections.synchronizedList(mutableListOf<CapturedRequest>())
    @Volatile
    private var handler: (HttpExchange) -> Unit = { exchange ->
        respond(exchange, 404, """{"error":"not configured"}""")
    }

    @Before
    fun setUp() {
        requests.clear()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val body = exchange.requestBody.use { it.readBytes().toString(Charsets.UTF_8) }
            val headers = exchange.requestHeaders.entries.associate { (key, value) ->
                key.lowercase() to value.joinToString(", ")
            }
            requests.add(CapturedRequest(exchange.requestMethod, exchange.requestURI.toString(), headers, body))
            handler(exchange)
        }
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}"
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun respond(exchange: HttpExchange, status: Int, body: String, setCookie: String? = null) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
        if (setCookie != null) {
            exchange.responseHeaders.add("Set-Cookie", setCookie)
        }
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun <T> OmpResult<T>.requireOk(): T = when (this) {
        is OmpResult.Ok -> value
        is OmpResult.Failure -> throw AssertionError("Expected Ok but was Failure($kind, $message)")
    }

    private fun OmpResult<*>.requireFailure(): OmpResult.Failure = when (this) {
        is OmpResult.Failure -> this
        is OmpResult.Ok -> throw AssertionError("Expected Failure but was Ok($value)")
    }

    private fun configuredStore(cookie: String = "cookie-1") =
        FakeStore(baseUrlValue = baseUrl, usernameValue = "alice", cookieValue = cookie)

    @Test
    fun loginSendsCredentialsAndPersistsSession() {
        val store = FakeStore()
        handler = { exchange ->
            respond(
                exchange,
                200,
                """{"ok":true,"user":{"username":"alice","isAdmin":true}}""",
                "omp_session=sess-1; Path=/; HttpOnly; SameSite=Lax"
            )
        }
        val api = OmpWebApi(store)
        val result = api.login("HTTP://127.0.0.1:${server.address.port}/", "alice", "geheim")
        val user = result.requireOk()
        assertEquals("alice", user.username)
        assertTrue(user.isAdmin)

        val request = requests.single()
        assertEquals("POST", request.method)
        assertEquals("/api/web-access/login", request.uri)
        assertEquals("application/json; charset=utf-8", request.headers["content-type"])
        assertEquals("application/json", request.headers["accept"])
        assertNull(request.headers["origin"])
        assertFalse(request.headers.keys.any { it.startsWith("sec-fetch-") })
        val body = JSONObject(request.body)
        assertEquals("geheim", body.getString("password"))
        assertEquals("alice", body.getString("username"))

        assertEquals(baseUrl, store.baseUrl())
        assertEquals("alice", store.username())
        assertEquals("sess-1", store.cookie())
    }

    @Test
    fun loginOmitsEmptyUsername() {
        val store = FakeStore()
        handler = { exchange ->
            respond(
                exchange,
                200,
                """{"ok":true,"user":{"username":"bob","isAdmin":false}}""",
                "omp_session=bob-cookie; Path=/"
            )
        }
        val api = OmpWebApi(store)
        val user = api.login(baseUrl, "   ", "pw").requireOk()
        assertEquals("bob", user.username)
        assertFalse(user.isAdmin)
        val body = JSONObject(requests.single().body)
        assertFalse(body.has("username"))
        assertEquals("bob", store.username())
    }

    @Test
    fun loginMaps401AndNetworkErrors() {
        val store = FakeStore()
        handler = { exchange ->
            respond(exchange, 401, """{"error":"Anmeldung fehlgeschlagen. Prüfen Sie das Passwort und versuchen Sie es erneut."}""")
        }
        val api = OmpWebApi(store)
        val failure = api.login(baseUrl, "alice", "falsch").requireFailure()
        assertEquals(OmpErrorKind.UNAUTHORIZED, failure.kind)
        assertTrue(failure.message.orEmpty().contains("Anmeldung fehlgeschlagen"))
        assertEquals("", store.cookie())

        val unusedPort = ServerSocket(0).use { it.localPort }
        val network = api.login("http://127.0.0.1:$unusedPort", "alice", "pw").requireFailure()
        assertEquals(OmpErrorKind.NETWORK, network.kind)
        assertTrue(network.message.orEmpty().contains("nicht erreichbar"))
    }

    @Test
    fun getCalendarSendsCookieRenewsItAndParsesEvents() {
        val store = configuredStore("old-cookie")
        var calls = 0
        handler = { exchange ->
            calls++
            if (calls == 1) {
                respond(
                    exchange,
                    200,
                    """{"events":[
                        {"id":"e1","title":"A","start":"2026-03-14T15:00","end":"2026-03-14T16:00","allDay":false,"description":null,"location":null,"unknown":"x"},
                        {"id":"e2","title":"B","start":"2026-03-14","end":"2026-03-15","allDay":true,"color":"violet"}
                    ],"exists":true}""",
                    "omp_session=new-cookie; Path=/"
                )
            } else {
                respond(exchange, 200, """{"events":[],"exists":false}""")
            }
        }
        val api = OmpWebApi(store)
        val events = api.getCalendar().requireOk()
        assertEquals(2, events.size)
        assertEquals("e1", events[0].id)
        assertEquals("A", events[0].title)
        assertNull(events[0].description)
        assertNull(events[0].location)
        assertNull(events[0].color)
        assertEquals(false, events[0].allDay)
        assertEquals("e2", events[1].id)
        assertEquals(true, events[1].allDay)
        assertEquals("violet", events[1].color)
        assertEquals("new-cookie", store.cookie())

        api.getCalendar().requireOk()
        assertEquals("GET", requests[0].method)
        assertEquals("/api/calendar", requests[0].uri)
        assertEquals("omp_session=old-cookie", requests[0].headers["cookie"])
        assertEquals("omp_session=new-cookie", requests[1].headers["cookie"])
        assertEquals("application/json", requests[0].headers["accept"])
        assertNull(requests[0].headers["origin"])
    }

    @Test
    fun createEventPostsJsonAndParsesCreatedEvent() {
        val store = configuredStore()
        handler = { exchange ->
            respond(
                exchange,
                201,
                """{"event":{"id":"srv-1","title":"Neuer Termin","start":"2026-03-14T15:00","end":"2026-03-14T16:00","allDay":false,"description":"Notiz","location":"Ort","color":"#ff00aa"}}"""
            )
        }
        val api = OmpWebApi(store)
        val created = api.createEvent(
            OmpEventInput(
                title = "  Neuer Termin  ",
                start = "2026-03-14T15:00",
                end = "2026-03-14T16:00",
                allDay = false,
                description = "Notiz",
                location = "Ort",
                color = "#FF00AA"
            )
        ).requireOk()
        assertEquals("srv-1", created.id)
        assertEquals("Neuer Termin", created.title)
        assertEquals("#ff00aa", created.color)
        assertEquals("Notiz", created.description)
        assertEquals("Ort", created.location)

        val request = requests.single()
        assertEquals("POST", request.method)
        assertEquals("/api/calendar", request.uri)
        assertEquals("application/json; charset=utf-8", request.headers["content-type"])
        assertEquals("omp_session=cookie-1", request.headers["cookie"])
        assertNull(request.headers["origin"])
        assertFalse(request.headers.keys.any { it.startsWith("sec-fetch-") })
        val body = JSONObject(request.body)
        assertEquals("Neuer Termin", body.getString("title"))
        assertEquals("2026-03-14T15:00", body.getString("start"))
        assertEquals("2026-03-14T16:00", body.getString("end"))
        assertFalse(body.getBoolean("allDay"))
        assertEquals("Notiz", body.getString("description"))
        assertEquals("Ort", body.getString("location"))
        assertEquals("#ff00aa", body.getString("color"))
    }

    @Test
    fun createEventOmitsEmptyOptionalFieldsAndDefaultsColor() {
        val store = configuredStore()
        handler = { exchange ->
            respond(
                exchange,
                201,
                """{"event":{"id":"srv-2","title":"T","start":"2026-03-14","end":"2026-03-14","allDay":true}}"""
            )
        }
        val api = OmpWebApi(store)
        api.createEvent(
            OmpEventInput("T", "2026-03-14", "2026-03-14", true, "   ", "", null)
        ).requireOk()
        val body = JSONObject(requests.single().body)
        assertFalse(body.has("description"))
        assertFalse(body.has("location"))
        assertEquals("accent", body.getString("color"))
        assertTrue(body.getBoolean("allDay"))
    }

    @Test
    fun updateEventPatchesAllFieldsAndEncodesId() {
        val store = configuredStore()
        handler = { exchange ->
            respond(
                exchange,
                200,
                """{"event":{"id":"a/b","title":"Titel","start":"2026-03-14T15:00","end":"2026-03-14T16:00","allDay":false,"description":null,"location":null,"color":"accent"}}"""
            )
        }
        val api = OmpWebApi(store)
        val updated = api.updateEvent(
            "a/b",
            OmpEventInput("  Titel ", "2026-03-14T15:00", "2026-03-14T16:00", false, null, "  ", null)
        ).requireOk()
        assertEquals("a/b", updated.id)
        assertNull(updated.description)
        assertNull(updated.location)

        val request = requests.single()
        assertEquals("PATCH", request.method)
        assertEquals("/api/calendar/a%2Fb", request.uri)
        assertEquals("application/json; charset=utf-8", request.headers["content-type"])
        assertEquals("omp_session=cookie-1", request.headers["cookie"])
        val body = JSONObject(request.body)
        assertEquals("Titel", body.getString("title"))
        assertEquals("2026-03-14T15:00", body.getString("start"))
        assertEquals("2026-03-14T16:00", body.getString("end"))
        assertFalse(body.getBoolean("allDay"))
        assertTrue(body.has("description"))
        assertTrue(body.isNull("description"))
        assertTrue(body.has("location"))
        assertTrue(body.isNull("location"))
        assertEquals("accent", body.getString("color"))
    }

    @Test
    fun updateEventSendsHexColorNormalized() {
        val store = configuredStore()
        handler = { exchange ->
            respond(
                exchange,
                200,
                """{"event":{"id":"ev-1","title":"T","start":"2026-03-14T15:00","end":"2026-03-14T16:00","allDay":false,"color":"#aabbcc"}}"""
            )
        }
        val api = OmpWebApi(store)
        api.updateEvent(
            "ev-1",
            OmpEventInput("T", "2026-03-14T15:00", "2026-03-14T16:00", false, "Notiz", "Ort", "#ABC")
        ).requireOk()
        val body = JSONObject(requests.single().body)
        assertEquals("#aabbcc", body.getString("color"))
        assertEquals("Notiz", body.getString("description"))
        assertEquals("Ort", body.getString("location"))
    }

    @Test
    fun deleteEventUsesDeleteWithoutContentTypeAndMaps404() {
        val store = configuredStore()
        var status = 200
        var responseBody = """{"ok":true}"""
        handler = { exchange -> respond(exchange, status, responseBody) }
        val api = OmpWebApi(store)
        api.deleteEvent("ev-1").requireOk()

        val request = requests.single()
        assertEquals("DELETE", request.method)
        assertEquals("/api/calendar/ev-1", request.uri)
        assertNull(request.headers["content-type"])
        assertEquals("omp_session=cookie-1", request.headers["cookie"])
        assertEquals("", request.body)

        status = 404
        responseBody = """{"error":"Event not found"}"""
        val failure = api.deleteEvent("ev-1").requireFailure()
        assertEquals(OmpErrorKind.NOT_FOUND, failure.kind)
        assertEquals("Event not found", failure.message)
    }

    @Test
    fun errorStatusMapping() {
        val store = configuredStore()
        var status = 500
        var body = "{}"
        handler = { exchange -> respond(exchange, status, body) }
        val api = OmpWebApi(store)
        val cases = listOf(
            401 to OmpErrorKind.UNAUTHORIZED,
            403 to OmpErrorKind.FORBIDDEN,
            400 to OmpErrorKind.BAD_REQUEST,
            404 to OmpErrorKind.NOT_FOUND,
            413 to OmpErrorKind.TOO_LARGE,
            500 to OmpErrorKind.SERVER,
            503 to OmpErrorKind.SERVER
        )
        for ((code, expected) in cases) {
            status = code
            body = """{"error":"Detail $code"}"""
            val failure = api.getCalendar().requireFailure()
            assertEquals("status $code", expected, failure.kind)
            assertEquals("Detail $code", failure.message)
        }
        status = 500
        body = "not json"
        val noMessage = api.getCalendar().requireFailure()
        assertEquals(OmpErrorKind.SERVER, noMessage.kind)
        assertNull(noMessage.message)
    }

    @Test
    fun networkErrorMapsToNetwork() {
        val unusedPort = ServerSocket(0).use { it.localPort }
        val store = FakeStore(baseUrlValue = "http://127.0.0.1:$unusedPort", cookieValue = "c")
        val api = OmpWebApi(store)
        val failure = api.getCalendar().requireFailure()
        assertEquals(OmpErrorKind.NETWORK, failure.kind)
        assertNull(failure.message)
    }

    @Test
    fun importParsesPreviewAndApply() {
        val store = configuredStore()
        var lastBody: JSONObject? = null
        handler = { exchange ->
            lastBody = JSONObject(requests.last().body)
            val body = if (lastBody!!.getBoolean("apply")) {
                """{"applied":true,"events":[{"id":"i1","title":"Import","start":"2026-05-01","end":"2026-05-02","allDay":true}],"report":{"imported":1,"skipped":[],"ignored":{"alarms":0,"attendees":0,"categories":0,"organizers":0,"urls":0,"statuses":0,"transparencies":0,"timezones":0,"otherComponents":0},"unexpandedRecurrences":0,"warnings":[]}}"""
            } else {
                """{"applied":false,"events":[{"id":"i1","title":"Import","start":"2026-05-01","end":"2026-05-02","allDay":true}],"report":{"imported":1,"skipped":[{"reason":"duplicate","detail":"schon da"}],"ignored":{"alarms":2,"timezones":1},"unexpandedRecurrences":3,"warnings":["warn"]}}"""
            }
            respond(exchange, 200, body)
        }
        val api = OmpWebApi(store)
        val preview = api.importIcs("BEGIN:VCALENDAR\nEND:VCALENDAR", apply = false).requireOk()
        assertFalse(preview.applied)
        assertEquals(1, preview.events.size)
        assertEquals("Import", preview.events[0].title)
        assertEquals(true, preview.events[0].allDay)
        assertEquals(1, preview.report.imported)
        assertEquals(1, preview.report.skipped.size)
        assertEquals("duplicate", preview.report.skipped[0].reason)
        assertEquals("schon da", preview.report.skipped[0].detail)
        assertEquals(2, preview.report.ignored.alarms)
        assertEquals(1, preview.report.ignored.timezones)
        assertEquals(0, preview.report.ignored.attendees)
        assertEquals(0, preview.report.ignored.otherComponents)
        assertEquals(3, preview.report.unexpandedRecurrences)
        assertEquals(listOf("warn"), preview.report.warnings)

        val request = requests.single()
        assertEquals("POST", request.method)
        assertEquals("/api/calendar/import", request.uri)
        assertEquals("application/json; charset=utf-8", request.headers["content-type"])
        assertEquals("omp_session=cookie-1", request.headers["cookie"])
        assertNotNull(lastBody)
        assertEquals("BEGIN:VCALENDAR\nEND:VCALENDAR", lastBody!!.getString("ics"))
        assertFalse(lastBody!!.getBoolean("apply"))

        val applied = api.importIcs("BEGIN:VCALENDAR\nEND:VCALENDAR", apply = true).requireOk()
        assertTrue(applied.applied)
        assertEquals(1, applied.events.size)
        assertEquals(0, applied.report.skipped.size)
        assertEquals(0, applied.report.ignored.alarms)
        assertTrue(lastBody!!.getBoolean("apply"))
    }

    @Test
    fun importMaps413And400() {
        val store = configuredStore()
        var status = 413
        var body = """{"error":"too large"}"""
        handler = { exchange -> respond(exchange, status, body) }
        val api = OmpWebApi(store)
        val tooLarge = api.importIcs("ics", false).requireFailure()
        assertEquals(OmpErrorKind.TOO_LARGE, tooLarge.kind)
        assertEquals("too large", tooLarge.message)

        status = 400
        body = """{"error":"The text is not an ICS calendar"}"""
        val badRequest = api.importIcs("ics", false).requireFailure()
        assertEquals(OmpErrorKind.BAD_REQUEST, badRequest.kind)
        assertEquals("The text is not an ICS calendar", badRequest.message)
    }

    @Test
    fun logoutClearsCookieAndKeepsBaseAndUsername() {
        val store = configuredStore("cookie-1")
        handler = { exchange -> respond(exchange, 500, """{"error":"kaputt"}""") }
        val api = OmpWebApi(store)
        api.logout()
        assertEquals("", store.cookie())
        assertEquals(baseUrl, store.baseUrl())
        assertEquals("alice", store.username())
        val request = requests.single()
        assertEquals("DELETE", request.method)
        assertEquals("/api/web-access/login", request.uri)
        assertEquals("omp_session=cookie-1", request.headers["cookie"])
        assertNull(request.headers["content-type"])
    }

    @Test
    fun validateBaseUrlDelegatesToUrlRules() {
        val api = OmpWebApi(FakeStore())
        assertNull(api.validateBaseUrl("http://example.com:8080"))
        assertNotNull(api.validateBaseUrl("example.com"))
        assertNotNull(api.validateBaseUrl("http://example.com/path"))
    }
}
