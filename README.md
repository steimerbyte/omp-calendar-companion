# OMP Kalender (omp-web Companion)

Repository: <https://github.com/steimerbyte/omp-calendar-companion>

Basiert auf **Fossify Calendar** (GPL-3.0, [FossifyOrg/Calendar](https://github.com/FossifyOrg/Calendar)) – angepasst für **omp-web**.

Dieses Repository ist ein Fork: Der Quellcode steht vollständig hier im Repo und unterliegt weiterhin der **GPL-3.0** (siehe [`LICENSE`](LICENSE)). Die Copyright- und Lizenzheader der Fossify-Quellen bleiben unverändert.

Der OMP Kalender ist der Android-Begleiter für den Kalender von omp-web. omp-web ist die einzige Datenquelle; die lokale Room-Datenbank dient nur noch als Cache, damit die Fossify-Ansichten und der Termin-Editor unverändert funktionieren.

## Funktionen

- Anmeldung an omp-web (Adresse, optionaler Benutzername, Passwort) mit Cookie `omp_session`
- Kalenderansichten: Monat, Woche, Tag, Jahr und Agenda-Liste
- Termine anlegen, bearbeiten und löschen über die omp-web-API (`GET/POST/PATCH/DELETE /api/calendar`)
- ICS-Import über die Server-Route `/api/calendar/import` (Vorschau mit `apply: false`, Import mit `apply: true`; die Datei wird nicht lokal geparst)
- Farben als Preset (`accent`, `success`, `warning`, `danger`, `violet`) oder Hex-Code (`#rrggbb`)
- Titel, Ort und Notiz (Beschreibung)

## Voraussetzungen

- JDK 21 (z. B. `JAVA_HOME=/pfad/zu/jdk-21`)
- Android SDK mit Plattform 36 (`platforms/android-36`, Build-Tools 35/36); `ANDROID_HOME` bzw. `ANDROID_SDK_ROOT` muss auf das SDK zeigen

## Build

Alle Gradle-Läufe nutzen höchstens 2 Jobs/Threads und den globalen Build-Lock. Die Umgebungsvariablen für JDK und Android SDK vorher setzen (die Pfade unten sind Beispiele):

```bash
export JAVA_HOME=/pfad/zu/jdk-21
export ANDROID_HOME=/pfad/zu/android-sdk
export ANDROID_SDK_ROOT="$ANDROID_HOME"

cd <repo>
flock -w 1800 /tmp/omp-global-build.lock -c \
  './gradlew --no-daemon --max-workers=2 -Dorg.gradle.workers.max=2 -Dorg.gradle.jvmargs="-Xmx3g -XX:MaxMetaspaceSize=1g" :app:assembleFossDebug'
```

Unit-Tests:

```bash
flock -w 1800 /tmp/omp-global-build.lock -c \
  './gradlew --no-daemon --max-workers=2 -Dorg.gradle.workers.max=2 -Dorg.gradle.jvmargs="-Xmx3g -XX:MaxMetaspaceSize=1g" :app:testFossDebugUnitTest'
```

- `applicationId`: `com.steimerbyte.ompcalendar` (Debug-Suffix `.debug`)
- `namespace`: `com.steimerbyte.ompcalendar`
- Ziel-Build: `fossDebug`
- Version: `1.13.0-omp.1`

## Einrichtung

1. App starten; beim ersten Start erscheint die Anmeldung.
2. omp-web-Adresse eingeben (mit Schema, z. B. `https://kalender.example.com` oder `http://192.0.2.10:3000`; Schema ist Pflicht, Pfad/Query/Fragment sind nicht erlaubt).
3. Optional Benutzername (leer = konfigurierter Einzelbenutzer von omp-web) und Passwort eingeben.
4. Nach erfolgreicher Anmeldung speichert die App Basis-URL, Benutzername und das `omp_session`-Cookie. Der Cookie wird bei jeder Antwort mit `Set-Cookie` gleitend erneuert.
5. Bei abgelaufener Sitzung (HTTP 401) wird der Cookie verworfen und die Login-Ansicht mit Hinweis geöffnet; Basis-URL und Benutzername bleiben für die Vorbelegung erhalten.

`http://` wird unterstützt (Cleartext ist im Manifest erlaubt), die Login-Ansicht weist aber auf die unverschlüsselte Verbindung hin. Für den Betrieb über das Internet ist `https://` gedacht.

## Synchronisation

- Kein SSE-Stream: Der Kalender wird beim Zurückkehren in die App (onResume, gedrosselt auf höchstens einmal alle 30 Sekunden), beim manuellen Aktualisieren und nach Änderungen über die omp-web-API synchronisiert. Es gibt keine Offline-Bearbeitung und keine Hintergrund-Synchronisation.
- `EventsHelper.syncFromServer()` lädt `GET /api/calendar`, aktualisiert den Room-Cache (Upsert über `remote_id`, lokale IDs bleiben erhalten) und entfernt Einträge, die auf dem Server nicht mehr existieren oder keine `remote_id` haben.
- Es gibt genau einen lokalen Kalender (`LOCAL_CALENDAR_ID = 1`), der in der Konfiguration sichtbar geschaltet wird.

## API- und Feldgrenzen

- Zeitform: lokale Wandzeit ohne Zone. Mit Uhrzeit: `YYYY-MM-DDTHH:mm`; ganztägig: `YYYY-MM-DD`.
- Ganztägige Termine: `end` ist der **letzte Tag einschließlich**. Im lokalen Cache gilt die Fossify-Konvention: Beginn 00:00 des Starttages, Ende 12:00 (noon) des letzten Tages.
- Titel: maximal 300 Zeichen; Beschreibung und Ort: maximal 4000 Zeichen (werden an den Rändern getrimmt; leere Angaben werden nicht gesendet bzw. per `null` gelöscht).
- Farben: Preset-Name oder `#rrggbb` (auch `#rgb` wird akzeptiert und zu `#rrggbb` normalisiert). Der Server kann Farben nicht auf den Default zurücksetzen; die App sendet daher immer einen gültigen Farbwert (Default `accent`).
- ICS-Import: maximal 2 MiB (Server-Limit `/api/calendar/import`), Antwort enthält Bericht mit übersprungenen Einträgen, ignorierten ICS-Eigenschaften und Warnungen.
- Fehlerabbildung: 401 `UNAUTHORIZED`, 403 `FORBIDDEN`, 400 `BAD_REQUEST`, 404 `NOT_FOUND`, 413 `TOO_LARGE`, 5xx `SERVER`, Netzwerk-/Timeout-Fehler `NETWORK`.

## Bekannte Grenzen

- Keine Wiederholungstermine, keine Erinnerungen/Benachrichtigungen, keine Teilnehmer, keine Zeitzonenverwaltung, keine Kalenderauswahl (nur der omp-web-Kalender).
- Keine Offline-Bearbeitung: Änderungen und Löschungen benötigen eine erreichbare omp-web-Instanz; die lokale Room-Datenbank ist nur Cache, keine Datenquelle.
- Zeitzone = Geräte-Wandzeit; omp-web speichert keine Zonen.
- ICS-Import max. 2 MiB, Verarbeitung serverseitig (kein lokaler Parser, keine lokale Exportfunktion).
- Keine Tasks, keine Kontakt-/Geburtstags-/Feiertagsfunktionen, keine Widgets, kein CalDAV.
- Keine Backup-Sicherung des Session-Cookies (`android:allowBackup="false"`).

## Berechtigungen

Die App fordert ausschließlich `android.permission.INTERNET` an.

## Vorschauen

- UI-Vorschauen: siehe [`docs/previews/`](docs/previews/)

## Lizenz

Dieses Projekt steht unter der **GNU General Public License v3.0 (GPL-3.0)** – siehe [`LICENSE`](LICENSE).

Es ist ein Fork von [Fossify Calendar](https://github.com/FossifyOrg/Calendar) (GPL-3.0). Die Copyright- und Lizenzhinweise der Upstream-Quellen bleiben unverändert; der vollständige Quellcode liegt in diesem Repository.

- SPDX: `GPL-3.0-only`
- Source-available/Open Source unter GPL-3.0; keine Umstellung auf MITNC.
