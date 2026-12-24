package com.steimerbyte.ompcalendar.ompweb

import java.net.URI

object OmpUrl {
    /**
     * Prueft eine omp-web-Adresse. `null` heisst gueltig, sonst deutscher Fehlertext.
     * Akzeptiert nur http/https ohne Pfad, Query, Fragment oder Zugangsdaten.
     */
    fun validateBaseUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Bitte geben Sie die omp-web-Adresse ein."
        if (!trimmed.contains("://")) {
            return "Bitte geben Sie eine vollständige Adresse mit http:// oder https:// an."
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return "Die Adresse ist ungültig."
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            return "Nur http:// und https:// werden unterstützt."
        }
        if (uri.rawUserInfo != null) {
            return "Die Adresse darf keine Zugangsdaten enthalten."
        }
        if (uri.host.isNullOrBlank()) {
            return "Die Adresse muss einen Host enthalten."
        }
        val port = uri.port
        if (port != -1 && (port < 1 || port > 65535)) {
            return "Der Port ist ungültig."
        }
        if (uri.rawQuery != null || uri.rawFragment != null) {
            return "Die Adresse darf keine Parameter oder Sprungmarken enthalten."
        }
        val path = uri.rawPath.orEmpty()
        if (path.isNotEmpty() && path != "/") {
            return "Die Adresse darf keinen Pfad enthalten."
        }
        return null
    }

    /** Normalisierter Ursprung: scheme://host[:port], klein, ohne abschliessenden Slash. */
    fun normalizeBaseUrl(raw: String): String {
        val uri = URI(raw.trim())
        val scheme = uri.scheme.lowercase()
        val host = uri.host.lowercase()
        return if (uri.port != -1) "$scheme://$host:${uri.port}" else "$scheme://$host"
    }

    /** `true`, wenn die Adresse unverschluesselt ist (http, nicht https). */
    fun isInsecure(raw: String): Boolean =
        raw.trim().startsWith("http://", ignoreCase = true)
}
