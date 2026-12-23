# Design-Previews – OMP Kalender

Statische SVG-Vorschaubilder (412 × 915) für die Android-Companion-App **OMP Kalender**
für omp-web. Die App ist ein Fork von **Fossify Calendar** (`FossifyOrg/Calendar`,
GPL-3.0) – **UI basiert auf Fossify Calendar, GPL-3.0**. Aufbau, Theme, Icons,
Termin-Darstellung und App-Icon folgen dem Fossify-Calendar-Original (helles
Grün-Theme der offiziellen Screenshots, Launcher-Icon `#106D20`, Dialoge in der
Material-You-Fläche `#DEF7E6`). Inhalte sind ausschließlich echte omp-web-Termine –
keine Feiertage, Geburtstage, Aufgaben, Erinnerungen, Teilnehmer, Zeitzonen oder
Kalenderauswahl.

Datumsbasis aller Szenen: **heute = Mittwoch, 9. Dezember 2026, KW 50**.
Woche beginnt Montag, 24h-Zeit, Datum `DD.MM.YYYY`, ICS-Import über
`/api/calendar/import`.

| Datei | Szene | Was gezeigt wird |
|---|---|---|
| [month.svg](month.svg) | Monatsansicht | Fossify-Monatsraster Mo–So (Dezember 2026) mit Tageszahlen, Heute-Kreis am 9.12., soliden Event-Chips (max. 3 pro Tag) für alle Termine inkl. 24. und 31.12., Suchleiste, Monatsnavigation, FAB und Schnellfilter-Leiste. |
| [week.svg](week.svg) | Wochenansicht | KW 50 mit 7 Tagesspalten, Stundenraster 07:00–17:xx (scrollbar, 60dp/Stunde) und Ganztägig-Zeile „Wartungsfenster“ (7.12.); Termine als solide Event-Blöcke (Mi drei, Do „Abstimmung Kalender“, Fr „Release v0.32“; „Weihnachtsfeier“ um 19:00 liegt unterhalb des sichtbaren Ausschnitts), Jetzt-Linie bei 09:41 in der Mittwochsspalte, Tagesanzahl-Slider „7 Tage“ (kein FAB, wie in Fossify). |
| [day.svg](day.svg) | Tagesansicht | Fossify-Tagesansicht mit Top-Navigation „Mittwoch, 9. Dezember“ und Termin-Karten (Farbbalken links, Titel, Zeit, Ort) für 10:00, 14:00 und 16:00 Uhr. |
| [agenda.svg](agenda.svg) | Ereignisliste (Agenda) | KW 50 als Fossify-Eventliste: Monatskopf „DEZEMBER“, Tagesgruppen (7., 9. mit grünem Heute-Kopf, 10., 11., 12. Dezember), Karten mit Zeit und Ort; tagesfreie Tage fehlen. |
| [view-switch.svg](view-switch.svg) | Ansicht wechseln | Fossify-`RadioGroupDialog` über der Monatsansicht (ohne Titel): Tagesansicht, Wochenansicht, Monatsansicht (aktiv), Monats- und Tagesansicht, Jahresansicht, Einfache Terminliste – die Fossify-Art, Ansichten ohne Bottom-Navigation zu wechseln. |
| [event-editor.svg](event-editor.svg) | Termin bearbeiten | Fossify-Editor mit Mint-Top-Bar (Zurück, Titel, Häkchen = Speichern) und ausschließlich omp-web-Feldern: Titel, Ort, Notiz, Ganztägig, Beginn/Ende (Datum + Uhrzeit), 5 Farb-Presets + Benutzerdefiniert mit Hex-Feld (`#rgb`/`#rrggbb`), Hinweis und „Termin löschen“. |
| [delete-confirm.svg](delete-confirm.svg) | Löschbestätigung | Abgedimmter Editor mit zentriertem Fossify-AlertDialog „„Design review“ löschen?“ inkl. Erklärtext und Aktionen „Abbrechen“ / „Termin löschen“ (zweistufiges Löschen). |
| [date-picker.svg](date-picker.svg) | Datumsauswahl | Android-/Fossify-DatePickerDialog über dem Editor: „Datum auswählen“, „Dezember 2026“ mit Pfeilen, Wochentagskürzel M D M D F S S, 6-Wochen-Raster mit ausgewähltem 9.12. im grünen Kreis, „Abbrechen“ / „OK“. |
| [time-picker.svg](time-picker.svg) | Uhrzeitauswahl | Android-/Material-TimePickerDialog im Fossify-Grün: 24h-Anzeige 10:00, Toggle „Stunde“/„Minute“ (Stunde aktiv), 2:1-Zifferblatt (außen 1–12, innen 00/13–23) mit Zeiger auf 10, „Abbrechen“ / „OK“. |
| [login.svg](login.svg) | Anmeldung / Einrichtung | Einrichtung für omp-web mit Fossify-App-Icon, Titel „OMP Kalender“, Feldern für omp-web-Adresse, Benutzername und Passwort (Augen-Icon), Button „Anmelden“ und Hinweis zur Kontospeicherung. |
| [ics-import.svg](ics-import.svg) | ICS-Import | Fossify-AlertDialog „Termine importieren“ über abgedimmter Monatsansicht: Dateizeile `urlaub-2027.ics` (12,4 KB), Vorschau „3 Termine würden importiert“, Übersprungen, Verworfene Formate, Warnung zu fremder Zeitzone, „Abbrechen“ / „Importieren“. |

## Vorschauen

![Monatsansicht](month.svg)

![Wochenansicht](week.svg)

![Tagesansicht](day.svg)

![Ereignisliste](agenda.svg)

![Ansicht wechseln](view-switch.svg)

![Termin bearbeiten](event-editor.svg)

![Löschbestätigung](delete-confirm.svg)

![Datumsauswahl](date-picker.svg)

![Uhrzeitauswahl](time-picker.svg)

![Anmeldung](login.svg)

![ICS-Import](ics-import.svg)

## Erzeugung

Alle 11 Dateien werden deterministisch und idempotent von
`python3 scripts/render_previews.py` erzeugt (nur Python-Standardbibliothek, keine
externen Schriften, Bilder, Skripte oder Animationen). Wie in Fossify Calendar gibt es
keine Bottom-Navigation: Die Ansichten werden über das Overflow-Menü und den Dialog
„Ansicht wechseln“ (bzw. „Ansicht ändern“) umgeschaltet. Nicht aufgenommen wurde eine
Tagesübersicht als Bottom-Sheet, da Fossify Calendar dafür keine eigene Ansicht nutzt –
die Tagesansicht dient als Äquivalent. Die Farb-Presets entsprechen den omp-web-Vorgaben
(Akzent `#1A73E8`, Erfolg `#188038`, Warnung `#E37400`, Gefahr `#D93025`, Violett
`#9334E6`).
