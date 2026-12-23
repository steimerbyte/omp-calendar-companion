#!/usr/bin/env python3
"""Erzeugt die statischen SVG-Design-Previews für „OMP Kalender“ (omp-web-Companion).

Die App ist ein Fork von Fossify Calendar (FossifyOrg/Calendar, GPL-3.0). Optik, Farben,
Icons und App-Icon sind an das Original angelehnt; Inhalte sind ausschließlich echte
omp-web-Termine (keine Feiertage, Geburtstage, Aufgaben, Erinnerungen oder Teilnehmer).
Reines Python-3-stdlib-Skript, deterministisch und idempotent.

Aufruf:  python3 scripts/render_previews.py
"""
from __future__ import annotations

import html
import math
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "docs" / "previews"

# ---------------------------------------------------------------------------
# Farben: Fossify-Calendar-Look (helles dynamisches Grün-Theme der offiziellen
# Screenshots; Launcher-Icon #106D20). Event-Farben = die 5 omp-web-Presets.
# ---------------------------------------------------------------------------
PRIMARY = "#00A572"            # FAB, Heute-Kreis, Akzente
PRIMARY_CONTAINER = "#BCE7D8"  # Suchleiste, Editor-Top-Bar (primary @ ~25 % auf Weiß)
ON_PRIMARY = "#FFFFFF"
ON_CONTAINER = "#13231D"
BACKGROUND = "#FFFFFF"
TEXT = "#2D2D2D"               # Fossify theme_light_text_color
TEXT_SECONDARY = "#757575"
TEXT_MUTED = "#9E9E9E"
DIVIDER = "#D5D5D5"            # divider_grey (#55808080) auf Weiß
HAIRLINE = "#E3E3E3"
CARD_STROKE = "#D2D2D2"
INPUT_LINE = PRIMARY
EVENT_ACCENT = "#1A73E8"
EVENT_SUCCESS = "#188038"
EVENT_WARNING = "#E37400"
EVENT_DANGER = "#D93025"
EVENT_VIOLET = "#9334E6"
SCRIM = "0.32"
DIALOG_BG = "#DEF7E6"  # Material-You-Dialogfläche (system_accent2_50, Fossify-Screenshot)

# App-Icon (Fossify Calendar Launcher): Hintergrund #106D20, Glyph aus
# app/src/main/res/drawable/ic_launcher_foreground.xml (GPL-3.0).
ICON_BG = "#106D20"
LAUNCHER_GLYPH_PATH = (
    "M181.8 362q-8.74 0-14.97-6.23-6.23-6.22-6.23-14.97V192.4q0-8.74 6.23-14.97 "
    "6.22-6.23 14.97-6.23h10.6v-10.6q0-4.51 3.05-7.55Q198.49 150 203 150t7.55 3.05q"
    "3.05 3.05 3.05 7.55v10.6h84.8v-10.6q0-4.51 3.05-7.55Q304.49 150 309 150t7.55 3.05q"
    "3.05 3.05 3.05 7.55v10.6h10.6q8.74 0 14.97 6.23 6.23 6.22 6.23 14.97v148.4q0 8.74"
    "-6.23 14.97-6.22 6.23-14.97 6.23zm0-21.2h148.4v-106H181.8zm74.2-63.6q-4.51 0-7.55"
    "-3.05-3.05-3.04-3.05-7.55t3.05-7.55Q251.49 256 256 256t7.55 3.05q3.05 3.05 3.05 7.55"
    " 0 4.51-3.05 7.55-3.04 3.05-7.55 3.05zm-42.4 0q-4.51 0-7.55-3.05-3.05-3.04-3.05-7.55t"
    "3.05-7.55q3.05-3.05 7.55-3.05 4.51 0 7.55 3.05 3.05 3.05 3.05 7.55 0 4.51-3.05 7.55"
    "-3.05 3.05-7.55 3.05zm84.8 0q-4.51 0-7.55-3.05-3.05-3.04-3.05-7.55t3.05-7.55q3.04-3.05"
    " 7.55-3.05t7.55 3.05q3.05 3.05 3.05 7.55 0 4.51-3.05 7.55-3.05 3.05-7.55 3.05zM256 "
    "319.6q-4.51 0-7.55-3.05-3.05-3.04-3.05-7.55t3.05-7.55q3.04-3.05 7.55-3.05t7.55 3.05q"
    "3.05 3.05 3.05 7.55 0 4.51-3.05 7.55-3.04 3.05-7.55 3.05zm-42.4 0q-4.51 0-7.55-3.05"
    "Q203 313.51 203 309t3.05-7.55q3.05-3.05 7.55-3.05 4.51 0 7.55 3.05 3.05 3.05 3.05 7.55"
    " 0 4.51-3.05 7.55-3.05 3.05-7.55 3.05zm84.8 0q-4.51 0-7.55-3.05-3.05-3.04-3.05-7.55t"
    "3.05-7.55q3.05-3.05 7.55-3.05 4.51 0 7.55 3.05Q309 304.49 309 309t-3.05 7.55q-3.05 "
    "3.05-7.55 3.05z"
)

# ---------------------------------------------------------------------------
# Material-Icons (Fossify/Commons nutzt ebenfalls Material-Icons, 24dp)
# ---------------------------------------------------------------------------
ICONS = {
    "search": "M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z",
    "grid_view": "M4 8h4V4H4v4zm6 12h4v-4h-4v4zm-6 0h4v-4H4v4zm0-6h4v-4H4v4zm6 0h4v-4h-4v4zm6-10v4h4V4h-4zm-6 4h4V4h-4v4zm6 6h4v-4h-4v4zm0 6h4v-4h-4v4z",
    "filter_list": "M10 18h4v-2h-4v2zM3 6v2h18V6H3zm3 7h12v-2H6v2z",
    "more_vert": "M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z",
    "chevron_left": "M15.41 7.41L14 6l-6 6 6 6 1.41-1.41L10.83 12z",
    "chevron_right": "M10 6L8.59 7.41 13.17 12l-4.58 4.59L10 18l6-6z",
    "arrow_back": "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z",
    "add": "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z",
    "check": "M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z",
    "delete": "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z",
    "schedule": "M11.99 2C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2zM12 20c-4.42 0-8-3.58-8-8s3.58-8 8-8 8 3.58 8 8-3.58 8-8 8zm.5-13H11v6l5.25 3.15.75-1.23-4.5-2.67z",
    "place": "M12 2C8.13 2 5 5.13 5 9c0 5.25 7 13 7 13s7-7.75 7-13c0-3.87-3.13-7-7-7zm0 9.5c-1.38 0-2.5-1.12-2.5-2.5s1.12-2.5 2.5-2.5 2.5 1.12 2.5 2.5-1.12 2.5-2.5 2.5z",
    "palette": "M12 3c-4.97 0-9 4.03-9 9s4.03 9 9 9c.83 0 1.5-.67 1.5-1.5 0-.39-.15-.74-.39-1.01-.23-.26-.38-.61-.38-.99 0-.83.67-1.5 1.5-1.5H16c2.76 0 5-2.24 5-5 0-4.42-4.03-8-9-8zm-5.5 9c-.83 0-1.5-.67-1.5-1.5S5.67 9 6.5 9 8 9.67 8 10.5 7.33 12 6.5 12zm3-4C8.67 8 8 7.33 8 6.5S8.67 5 9.5 5s1.5.67 1.5 1.5S10.33 8 9.5 8zm5 0c-.83 0-1.5-.67-1.5-1.5S13.67 5 14.5 5s1.5.67 1.5 1.5S15.33 8 14.5 8zm3 4c-.83 0-1.5-.67-1.5-1.5S16.67 9 17.5 9s1.5.67 1.5 1.5-.67 1.5-1.5 1.5z",
    "warning": "M1 21h22L12 2 1 21zm12-3h-2v-2h2v2zm0-4h-2v-4h2v4z",
    "check_circle": "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z",
    "visibility": "M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zM12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z",
    "description": "M14 2H6c-1.1 0-1.99.9-1.99 2L4 20c0 1.1.89 2 1.99 2H18c1.1 0 2-.9 2-2V8l-6-6zm2 16H8v-2h8v2zm0-4H8v-2h8v2zm-3-5V3.5L18.5 9H13z",
}

# ---------------------------------------------------------------------------
# Textbreiten (Noto Sans Regular/Medium/Bold, in 1/1000 em) für sauberes
# Kürzen und Umbruch ohne externe Abhängigkeiten.
# ---------------------------------------------------------------------------
WIDTH_CHARS = (
    " !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`"
    "abcdefghijklmnopqrstuvwxyz{|}~äöüÄÖÜß„“”‚‘’–—·…€°•×→←↑↓−"
)
_WIDTH_400 = (
    260, 269, 408, 646, 572, 831, 732, 225, 300, 300, 551, 572, 268, 322, 268, 372, 572, 572, 572, 572,
    572, 572, 572, 572, 572, 572, 268, 268, 572, 572, 572, 434, 899, 639, 650, 632, 730, 556, 519, 728,
    741, 339, 273, 619, 524, 907, 760, 781, 605, 781, 622, 549, 556, 731, 600, 930, 586, 566, 572, 329,
    372, 329, 572, 444, 281, 561, 615, 480, 615, 564, 344, 615, 618, 258, 258, 534, 258, 935, 618, 605,
    615, 615, 413, 479, 361, 618, 508, 786, 529, 510, 470, 380, 551, 380, 572, 561, 605, 618, 639, 781,
    731, 631, 416, 359, 359, 250, 175, 175, 500, 1000, 268, 791, 572, 428, 376, 572, 0, 0, 0, 0, 572,
)
_WIDTH_500 = (
    260, 273, 429, 646, 572, 852, 737, 237, 312, 312, 548, 572, 273, 321, 272, 385, 572, 572, 572, 572,
    572, 572, 572, 572, 572, 572, 272, 273, 572, 572, 572, 447, 899, 655, 654, 635, 731, 557, 528, 727,
    748, 354, 290, 632, 534, 918, 776, 784, 610, 784, 632, 550, 562, 738, 615, 941, 611, 584, 574, 330,
    385, 330, 572, 434, 306, 572, 620, 491, 620, 574, 357, 620, 627, 270, 270, 559, 270, 947, 627, 611,
    620, 620, 423, 486, 383, 627, 527, 807, 543, 528, 477, 384, 551, 384, 572, 572, 611, 627, 655, 784,
    738, 652, 445, 384, 384, 261, 187, 187, 500, 1000, 272, 810, 572, 427, 376, 572, 0, 0, 0, 0, 575,
)
_WIDTH_700 = (
    260, 282, 479, 646, 572, 902, 750, 266, 339, 339, 542, 572, 285, 320, 281, 415, 572, 572, 572, 572,
    572, 572, 572, 572, 572, 572, 281, 285, 572, 572, 572, 477, 898, 692, 665, 642, 732, 560, 549, 724,
    765, 389, 331, 664, 559, 943, 813, 791, 621, 791, 656, 551, 577, 756, 650, 967, 670, 626, 579, 331,
    415, 331, 572, 411, 365, 599, 632, 516, 632, 597, 387, 632, 650, 299, 298, 620, 298, 975, 650, 625,
    632, 632, 447, 502, 434, 650, 571, 856, 578, 571, 493, 394, 551, 394, 572, 599, 625, 650, 692, 791,
    756, 704, 513, 445, 445, 286, 217, 217, 500, 1000, 281, 855, 572, 424, 376, 572, 0, 0, 0, 0, 581,
)
_WIDTHS = {400: _WIDTH_400, 500: _WIDTH_500, 700: _WIDTH_700}
_CHAR_INDEX = {ch: i for i, ch in enumerate(WIDTH_CHARS)}
DEFAULT_CHAR_WIDTH = 560


def text_width(s, size, weight=400):
    table = _WIDTHS.get(weight, _WIDTH_400)
    total = 0
    for ch in s:
        idx = _CHAR_INDEX.get(ch)
        total += table[idx] if idx is not None else DEFAULT_CHAR_WIDTH
    return total * size / 1000.0


def ellipsize(s, max_w, size, weight=400):
    if text_width(s, size, weight) <= max_w:
        return s
    ell = "…"
    lo, hi = 0, len(s)
    while lo < hi:
        mid = (lo + hi + 1) // 2
        if text_width(s[:mid].rstrip() + ell, size, weight) <= max_w:
            lo = mid
        else:
            hi = mid - 1
    base = s[:lo].rstrip()
    return (base + ell) if base else ell


def wrap_lines(s, max_w, size, weight=400, max_lines=None):
    words = s.split()
    lines = []
    cur = ""
    for word in words:
        if not cur:
            cur = word if text_width(word, size, weight) <= max_w else ellipsize(word, max_w, size, weight)
            continue
        cand = cur + " " + word
        if text_width(cand, size, weight) <= max_w:
            cur = cand
        else:
            lines.append(cur)
            cur = word if text_width(word, size, weight) <= max_w else ellipsize(word, max_w, size, weight)
    if cur:
        lines.append(cur)
    if max_lines and len(lines) > max_lines:
        kept = lines[: max_lines - 1]
        kept.append(ellipsize(" ".join(lines[max_lines - 1:]), max_w, size, weight))
        lines = kept
    return lines


# ---------------------------------------------------------------------------
# SVG-Bausteine
# ---------------------------------------------------------------------------
def n(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s


def rect(x, y, w, h, fill, rx=0, extra=""):
    r = f' rx="{n(rx)}"' if rx else ""
    e = f" {extra}" if extra else ""
    return f'<rect x="{n(x)}" y="{n(y)}" width="{n(w)}" height="{n(h)}"{r} fill="{fill}"{e}/>'


def line(x1, y1, x2, y2, stroke, sw=1, extra=""):
    e = f" {extra}" if extra else ""
    return (
        f'<line x1="{n(x1)}" y1="{n(y1)}" x2="{n(x2)}" y2="{n(y2)}" '
        f'stroke="{stroke}" stroke-width="{n(sw)}"{e}/>'
    )


def circle(cx, cy, r, fill, extra=""):
    e = f" {extra}" if extra else ""
    return f'<circle cx="{n(cx)}" cy="{n(cy)}" r="{n(r)}" fill="{fill}"{e}/>'


def icon(name, cx, cy, size=24, fill=TEXT):
    s = size / 24.0
    return (
        f'<g transform="translate({n(cx - size / 2)} {n(cy - size / 2)}) scale({n(s)})">'
        f'<path d="{ICONS[name]}" fill="{fill}"/></g>'
    )


def text(x, y, s, size=14, fill=TEXT, weight=400, anchor="start", opacity=None, letter_spacing=None):
    attrs = f'x="{n(x)}" y="{n(y)}" font-size="{n(size)}" font-weight="{weight}" fill="{fill}"'
    if anchor != "start":
        attrs += f' text-anchor="{anchor}"'
    if opacity is not None:
        attrs += f' fill-opacity="{n(opacity)}"'
    if letter_spacing is not None:
        attrs += f' letter-spacing="{n(letter_spacing)}"'
    return f"<text {attrs}>{html.escape(s, quote=False)}</text>"


def status_bar(fg=TEXT):
    out = [text(16, 16.6, "9:41", 13, fg, 500)]
    for x, h in ((326, 4), (330.2, 6), (334.4, 8.5), (338.6, 11)):
        out.append(rect(x, 17.5 - h, 2.6, h, fg, 0.8))
    out.append(
        f'<path d="M346.5 11.4a9.2 9.2 0 0 1 13 0" fill="none" stroke="{fg}" '
        f'stroke-width="1.8" stroke-linecap="round"/>'
    )
    out.append(
        f'<path d="M349.3 14.2a5.2 5.2 0 0 1 7.4 0" fill="none" stroke="{fg}" '
        f'stroke-width="1.8" stroke-linecap="round"/>'
    )
    out.append(circle(353, 16.8, 1.35, fg))
    out.append(rect(372, 7.2, 20, 10.2, "none", 2.6, f'stroke="{fg}" stroke-width="1.2"'))
    out.append(rect(374, 9.2, 14.5, 6.2, fg, 1.2))
    out.append(rect(393, 10.2, 2, 4.2, fg, 1))
    return "".join(out)


def search_pill():
    out = [rect(16, 30, 380, 44, PRIMARY_CONTAINER, 22)]
    out.append(icon("search", 40, 52, 24, "#2B2B2B"))
    out.append(text(62, 58.2, "Suchen", 17, "#54605B", 400))
    out.append(icon("grid_view", 290, 52, 24, "#2B2B2B"))
    out.append(icon("filter_list", 332, 52, 24, "#2B2B2B"))
    out.append(icon("more_vert", 374, 52, 24, "#2B2B2B"))
    return "".join(out)


def fab(x=340, y=795):
    return rect(x, y, 56, 56, PRIMARY, 16, 'filter="url(#fabShadow)"') + icon(
        "add", x + 28, y + 28, 26, ON_PRIMARY
    )


def quick_filter_bar():
    """Fossify-Schnellfilter unten: ein omp-web-Kalender, aktive Linie 6dp."""
    out = [rect(0, 867, 412, 48, BACKGROUND)]
    out.append(text(206, 896, "Kalender", 14, TEXT, 500, "middle"))
    out.append(rect(0, 909, 412, 6, PRIMARY))
    return "".join(out)


def chrome_top():
    return [rect(0, 0, 412, 24, BACKGROUND), status_bar(TEXT), search_pill()]


# ---------------------------------------------------------------------------
# Beispieldaten (heute = Mittwoch, 9. Dezember 2026, KW 50)
# ---------------------------------------------------------------------------
MONTH_EVENTS = {
    7: [("Wartungsfenster", EVENT_WARNING)],
    9: [
        ("Design review", EVENT_ACCENT),
        ("Weekly sync", EVENT_WARNING),
        ("OpenScale Rollout", EVENT_VIOLET),
    ],
    10: [("Abstimmung Kalender", EVENT_SUCCESS)],
    11: [("Release v0.32", EVENT_ACCENT)],
    12: [("Weihnachtsfeier", EVENT_VIOLET)],
    24: [("Deploy freeze", EVENT_WARNING)],
    31: [("Jahresabschluss", EVENT_ACCENT)],
}


def december_cells():
    """6×7-Monatsraster Mo–So für Dezember 2026 (Nov 30 + Dez 1–31 + Jan 1–10)."""
    cells = [(30, False)] + [(d, True) for d in range(1, 32)] + [(d, False) for d in range(1, 11)]
    assert len(cells) == 42
    return cells


# ---------------------------------------------------------------------------
# 1) Monatsansicht (Fossify MonthView: Tageszahlen, Heute-Kreis, solide Chips)
# ---------------------------------------------------------------------------
def scene_month_body(include_fab=True):
    out = chrome_top()
    out.append(icon("chevron_left", 28, 102, 26, TEXT))
    out.append(text(206, 110, "Dezember 2026", 22, TEXT, 400, "middle"))
    out.append(icon("chevron_right", 384, 102, 26, TEXT))

    col_w = 412.0 / 7.0
    labels = ["Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"]
    for i, label in enumerate(labels):
        cx = (i + 0.5) * col_w
        is_today_col = i == 2
        out.append(
            text(
                cx, 143.5, label, 14,
                PRIMARY if is_today_col else TEXT,
                500 if is_today_col else 400,
                "middle",
            )
        )

    row_top0 = 152.0
    row_h = (867.0 - row_top0) / 6.0
    for idx, (day, in_month) in enumerate(december_cells()):
        r, c = divmod(idx, 7)
        col_x = c * col_w
        cx = col_x + col_w / 2.0
        top = row_top0 + r * row_h
        is_today = in_month and day == 9
        if is_today:
            out.append(circle(cx, top + 12.0, 11.2, PRIMARY))
            out.append(text(cx, top + 17.0, str(day), 14, ON_PRIMARY, 500, "middle"))
        else:
            out.append(
                text(
                    cx, top + 17.0, str(day), 14, TEXT, 400, "middle",
                    opacity=None if in_month else 0.38,
                )
            )
        if in_month and day in MONTH_EVENTS:
            # Kompakte solide Fossify-Chips (13dp hoch, 14dp Zeilenraster, 12sp)
            max_w = col_w - 4.0
            for k, (title, color) in enumerate(MONTH_EVENTS[day]):
                chip_y = top + 25.0 + k * 14.0
                out.append(rect(col_x + 1.0, chip_y, col_w - 2.0, 13.0, color, 3.5))
                out.append(
                    text(col_x + 2.0, chip_y + 10.2, ellipsize(title, max_w, 12, 400), 12, ON_PRIMARY)
                )

    if include_fab:
        out.append(fab())
    out.append(quick_filter_bar())
    return out


def scene_month():
    out = [rect(0, 0, 412, 915, BACKGROUND)]
    out.extend(scene_month_body())
    return out


# ---------------------------------------------------------------------------
# 2) Wochenansicht (Fossify WeekFragment: Stundenraster, solide Event-Blöcke)
# ---------------------------------------------------------------------------
WEEK_AXIS_W = 44.0
WEEK_GRID_TOP = 168.0
WEEK_GRID_BOTTOM = 823.0
WEEK_HOUR_H = 60.0


def week_col_w():
    return (412.0 - WEEK_AXIS_W) / 7.0


def week_hour_y(hour_float):
    return WEEK_GRID_TOP + (hour_float - 7.0) * WEEK_HOUR_H


def scene_week():
    out = [rect(0, 0, 412, 915, BACKGROUND)]
    out.extend(chrome_top())
    cw = week_col_w()

    # Kopf: links Monat + KW, rechts Wochentag + Datum
    out.append(text(22, 100, "Dez.", 12, TEXT, 400, "middle"))
    out.append(text(22, 117, "KW 50", 11, TEXT, 400, "middle"))
    days = [("Mo", "7"), ("Di", "8"), ("Mi", "9"), ("Do", "10"), ("Fr", "11"), ("Sa", "12"), ("So", "13")]
    for i, (wd, dn) in enumerate(days):
        cx = WEEK_AXIS_W + (i + 0.5) * cw
        is_today = i == 2
        out.append(
            text(cx, 100, wd, 13, PRIMARY if is_today else TEXT, 500 if is_today else 400, "middle")
        )
        out.append(text(cx, 121, dn, 14, PRIMARY if is_today else TEXT, 500, "middle"))

    out.append(line(0, 132, 412, 132, DIVIDER, 1))
    out.append(line(0, 168, 412, 168, DIVIDER, 1))
    out.append(line(WEEK_AXIS_W, 80, WEEK_AXIS_W, 867, DIVIDER, 1))

    # Ganztägig-Zeile: Wartungsfenster (Mo 7.12.)
    chip_x = WEEK_AXIS_W + 2.0
    chip_w = cw - 4.0
    out.append(rect(chip_x, 138, chip_w, 24, EVENT_WARNING, 2))
    out.append(
        text(chip_x + 2, 153.6, ellipsize("Wartungsfenster", chip_w - 4, 9, 400), 9, ON_PRIMARY)
    )

    # Stundenraster 07:00–17:xx (scrollbar; 18:00 liegt unter dem sichtbaren Bereich)
    for hr in range(7, 18):
        y = week_hour_y(float(hr))
        out.append(line(WEEK_AXIS_W, y, 412, y, DIVIDER, 1))
        out.append(text(22, y + 15, f"{hr:02d}:00", 12.5, TEXT, 400, "middle"))
    for i in range(8):
        x = WEEK_AXIS_W + i * cw
        out.append(line(x, 168, x, WEEK_GRID_BOTTOM, DIVIDER, 1))
    out.append(line(0, WEEK_GRID_BOTTOM, 412, WEEK_GRID_BOTTOM, DIVIDER, 1))

    # Termine als solide Blöcke (Fossify WeekEventMarker), Text weiß
    events = [
        (2, 10.0, 11.0, "Design review", EVENT_ACCENT),
        (2, 14.0, 15.0, "Weekly sync", EVENT_WARNING),
        (2, 16.0, 17.5, "OpenScale Rollout", EVENT_VIOLET),
        (3, 9.5, 10.5, "Abstimmung Kalender", EVENT_SUCCESS),
        (4, 15.0, 16.0, "Release v0.32", EVENT_ACCENT),
    ]
    for col, start, end, title, color in events:
        x = WEEK_AXIS_W + col * cw + 0.5
        w = cw - 1.0
        y = week_hour_y(start)
        h = (end - start) * WEEK_HOUR_H
        out.append(rect(x, y, w, h, color, 4))
        for k, ln in enumerate(wrap_lines(title, w - 3.0, 9.5, 500, max_lines=3)):
            out.append(text(x + 2.0, y + 12.5 + k * 12.5, ln, 9.5, ON_PRIMARY, 500))

    # Jetzt-Linie (Fossify CurrentTimeIndicatorView: dunkel, 10dp-Punkt) bei 09:41
    now_y = week_hour_y(9 + 41.0 / 60.0)
    today_left = WEEK_AXIS_W + 2 * cw
    today_right = WEEK_AXIS_W + 3 * cw
    dot_x = today_left
    out.append(line(dot_x, now_y, today_right - 1.5, now_y, TEXT, 1.5))
    out.append(circle(dot_x, now_y, 4.5, TEXT))

    # Fossify-Tagesanzahl-Slider („7 Tage“) über der Schnellfilter-Leiste
    out.append(rect(0, WEEK_GRID_BOTTOM, 412, 867 - WEEK_GRID_BOTTOM, BACKGROUND))
    track_y = 845.0
    out.append(line(16, track_y, 316, track_y, DIVIDER, 2.5))
    out.append(line(16, track_y, 166, track_y, PRIMARY, 2.5))
    out.append(circle(166, track_y, 6.5, PRIMARY))
    out.append(text(396, 849.5, "7 Tage", 13, TEXT, 400, "end"))

    out.append(quick_filter_bar())
    return out


# ---------------------------------------------------------------------------
# Gemeinsame Termin-Karte (Fossify EventListItem: 16dp-Radius, linker Farbbalken)
# ---------------------------------------------------------------------------
def event_card(x, y, w, h, title, time, desc, color):
    out = [rect(x, y, w, h, BACKGROUND, 16, f'stroke="{CARD_STROKE}" stroke-width="1"')]
    out.append(
        f'<path d="M{n(x + 16)} {n(y)} A16 16 0 0 0 {n(x)} {n(y + 16)} '
        f'V{n(y + h - 16)} A16 16 0 0 0 {n(x + 16)} {n(y + h)} Z" fill="{color}"/>'
    )
    max_w = w - 56.0
    out.append(text(x + 40, y + 25, ellipsize(title, max_w, 17, 400), 17, TEXT))
    out.append(text(x + 40, y + 46, time, 14, "#6B6B6B"))
    if desc:
        out.append(text(x + 40, y + 65, ellipsize(desc, max_w, 14, 400), 14, "#6B6B6B"))
    return "".join(out)


# ---------------------------------------------------------------------------
# 3) Tagesansicht (Fossify DayFragment: Top-Navigation + Terminliste)
# ---------------------------------------------------------------------------
def scene_day():
    out = [rect(0, 0, 412, 915, BACKGROUND)]
    out.extend(chrome_top())
    out.append(icon("chevron_left", 28, 102, 26, TEXT))
    out.append(text(206, 110, "Mittwoch, 9. Dezember", 22, TEXT, 400, "middle"))
    out.append(icon("chevron_right", 384, 102, 26, TEXT))

    y = 132.0
    for title, time, color in (
        ("Design review", "10:00 - 11:00", EVENT_ACCENT),
        ("Weekly sync", "14:00 - 15:00", EVENT_WARNING),
        ("OpenScale Rollout", "16:00 - 17:30", EVENT_VIOLET),
    ):
        out.append(event_card(16, y, 380, 74, title, time, "Raum 3.12", color))
        y += 74 + 8

    out.append(fab())
    out.append(quick_filter_bar())
    return out


# ---------------------------------------------------------------------------
# 4) Ereignisliste/Agenda (Fossify EventListFragment: Monats- und Tagesköpfe)
# ---------------------------------------------------------------------------
def scene_agenda():
    out = [rect(0, 0, 412, 915, BACKGROUND)]
    out.extend(chrome_top())
    out.append(text(16, 110, "DEZEMBER", 22, PRIMARY, 300))

    groups = [
        ("7 Montag", False, [("Wartungsfenster", "Ganztags", None, EVENT_WARNING)]),
        (
            "9 Mittwoch",
            True,
            [
                ("Design review", "10:00 - 11:00", "Raum 3.12", EVENT_ACCENT),
                ("Weekly sync", "14:00 - 15:00", "Raum 3.12", EVENT_WARNING),
                ("OpenScale Rollout", "16:00 - 17:30", "Raum 3.12", EVENT_VIOLET),
            ],
        ),
        ("10 Donnerstag", False, [("Abstimmung Kalender", "09:30 - 10:30", None, EVENT_SUCCESS)]),
        ("11 Freitag", False, [("Release v0.32", "15:00 - 16:00", None, EVENT_ACCENT)]),
        ("12 Samstag", False, [("Weihnachtsfeier", "19:00 - 22:00", None, EVENT_VIOLET)]),
    ]
    y = 126.0
    for label, is_today, events in groups:
        out.append(text(32, y + 18, label, 14, PRIMARY if is_today else TEXT, 400))
        y += 28
        for title, time, desc, color in events:
            h = 74 if desc else 54
            out.append(event_card(16, y, 380, h, title, time, desc, color))
            y += h + 8

    out.append(fab())
    out.append(quick_filter_bar())
    return out


# ---------------------------------------------------------------------------
# 4b) Ansicht wechseln (Fossify RadioGroupDialog über dem Overflow-Menü; ohne Titel)
# ---------------------------------------------------------------------------
def scene_view_switch():
    out = [rect(0, 0, 412, 915, BACKGROUND)]
    out.extend(scene_month_body(include_fab=True))
    out.append(rect(0, 0, 412, 915, "#000000", 0, f'fill-opacity="{SCRIM}"'))
    items = [
        "Tagesansicht",
        "Wochenansicht",
        "Monatsansicht",
        "Monats- und Tagesansicht",
        "Jahresansicht",
        "Einfache Terminliste",
    ]
    selected = 2  # Monatsansicht ist die aktuelle Ansicht
    x, w = 20.0, 372.0
    row_h = 48.0
    h = 24.0 + row_h * len(items)
    y0 = (915.0 - h) / 2.0
    out.append(rect(x, y0, w, h, DIALOG_BG, 28, 'filter="url(#dialogShadow)"'))
    for i, label in enumerate(items):
        cy = y0 + 12.0 + row_h * i + row_h / 2.0
        is_selected = i == selected
        ring = PRIMARY if is_selected else TEXT_SECONDARY
        out.append(circle(56, cy, 10, "none", f'stroke="{ring}" stroke-width="2"'))
        if is_selected:
            out.append(circle(56, cy, 5, PRIMARY))
        out.append(text(82, cy + 5.6, label, 16, TEXT, 400))
    return out


# ---------------------------------------------------------------------------
# 5) Termin-Editor (Fossify EventActivity-Stil; nur omp-web-Felder)
# ---------------------------------------------------------------------------
def editor_body():
    out = [rect(0, 0, 412, 915, BACKGROUND)]
    # Mintfarbene Status-/Toolbar-Zone wie im Fossify-Editor
    out.append(rect(0, 0, 412, 80, PRIMARY_CONTAINER))
    out.append(status_bar(ON_CONTAINER))
    out.append(icon("arrow_back", 28, 52, 24, ON_CONTAINER))
    out.append(text(56, 59, "Termin bearbeiten", 20, ON_CONTAINER, 500))
    out.append(icon("check", 382, 52, 24, ON_CONTAINER))

    # Titel (unterstrichenes Fossify-Eingabefeld)
    out.append(text(16, 124, "Design review", 17, TEXT))
    out.append(line(16, 136, 396, 136, INPUT_LINE, 1.5))

    # Ort + Pin
    out.append(text(16, 180, "Raum 3.12", 17, TEXT))
    out.append(icon("place", 372, 168, 24, PRIMARY))
    out.append(line(16, 192, 348, 192, INPUT_LINE, 1.5))

    # Notiz (mehrzeilig)
    note = "Agenda für den OpenScale-Rollout durchgehen und Termine bestätigen."
    for k, ln in enumerate(wrap_lines(note, 380, 17, 400, max_lines=2)):
        out.append(text(16, 230 + k * 26, ln, 17, TEXT))
    out.append(line(16, 272, 396, 272, INPUT_LINE, 1.5))

    out.append(line(0, 290, 412, 290, HAIRLINE, 1))

    # Ganztägig (Checkbox wie in Fossify, aus)
    out.append(icon("schedule", 28, 326, 24, TEXT))
    out.append(text(56, 332.5, "Ganztägig", 17, TEXT))
    out.append(rect(366, 315, 22, 22, "#FFFFFF", 2, 'stroke="#757575" stroke-width="2"'))

    # Beginn / Ende (Fossify: Datum links, Uhrzeit rechts, 24h)
    out.append(text(56, 374, "Beginn", 12, TEXT_SECONDARY))
    out.append(text(56, 400, "09.12.2026", 17, TEXT))
    out.append(text(396, 400, "10:00", 17, TEXT, 400, "end"))
    out.append(text(56, 456, "Ende", 12, TEXT_SECONDARY))
    out.append(text(56, 482, "09.12.2026", 17, TEXT))
    out.append(text(396, 482, "11:00", 17, TEXT, 400, "end"))

    out.append(line(0, 504, 412, 504, HAIRLINE, 1))

    # Farbe: 5 omp-web-Presets + Benutzerdefiniert (Hex-Feld)
    out.append(icon("palette", 28, 532, 24, TEXT))
    out.append(text(56, 538.5, "Farbe", 17, TEXT))
    swatches = [
        (66, EVENT_ACCENT), (118, EVENT_SUCCESS), (170, EVENT_WARNING),
        (222, EVENT_DANGER), (274, EVENT_VIOLET),
    ]
    for i, (sx, col) in enumerate(swatches):
        if i == 0:
            out.append(circle(sx, 570, 19.5, "none", f'stroke="{TEXT}" stroke-width="2"'))
        out.append(circle(sx, 570, 14, col))
    out.append(circle(344, 570, 15, "#FFFFFF", f'stroke="{TEXT_SECONDARY}" stroke-width="1.6"'))
    out.append(icon("add", 344, 570, 18, TEXT_SECONDARY))
    out.append(text(344, 597, "Benutzerdefiniert", 11, TEXT_SECONDARY, 400, "middle"))

    out.append(text(56, 622, "Benutzerdefinierter Hex-Wert", 11, TEXT_SECONDARY))
    out.append(circle(64, 641, 6.5, EVENT_ACCENT))
    out.append(text(80, 646, "#1A73E8", 16, TEXT, 500))
    out.append(text(396, 646, "#rgb oder #rrggbb", 11, TEXT_MUTED, 400, "end"))
    out.append(line(56, 656, 396, 656, INPUT_LINE, 1.5))

    out.append(line(0, 682, 412, 682, HAIRLINE, 1))
    out.append(
        text(16, 714, "Änderungen werden im Kalender des omp-web-Kontos gespeichert.", 12, TEXT_SECONDARY)
    )
    out.append(icon("delete", 28, 788, 24, EVENT_DANGER))
    out.append(text(56, 794, "Termin löschen", 16, EVENT_DANGER, 500))
    return out


def scene_event_editor():
    return editor_body()


# ---------------------------------------------------------------------------
# 6) Löschbestätigung (Fossify-AlertDialog über abgedimmtem Editor)
# ---------------------------------------------------------------------------
def scene_delete_confirm():
    out = editor_body()
    out.append(rect(0, 0, 412, 915, "#000000", 0, f'fill-opacity="{SCRIM}"'))
    title = "„Design review“ löschen?"
    body = "Der Termin wird endgültig aus dem Kalender entfernt."
    w = 332.0
    x = (412.0 - w) / 2.0
    pad = 24.0
    body_lines = wrap_lines(body, w - 2 * pad, 14, 400)
    h = 24 + 27 + 8 + len(body_lines) * 20 + 14 + 48 + 8
    y0 = (915.0 - h) / 2.0
    out.append(rect(x, y0, w, h, DIALOG_BG, 28, 'filter="url(#dialogShadow)"'))
    out.append(text(x + pad, y0 + 46, ellipsize(title, w - 2 * pad, 20, 500), 20, TEXT, 500))
    for i, ln in enumerate(body_lines):
        out.append(text(x + pad, y0 + 75 + i * 20, ln, 14, "#555555"))
    btn_top = y0 + 75 + (len(body_lines) - 1) * 20 + 20
    cy = btn_top + 24
    x_right = x + w - 14
    out.append(text(x_right, cy + 5, "Termin löschen", 14, EVENT_DANGER, 500, "end"))
    ab_end = x_right - text_width("Termin löschen", 14, 500) - 26
    out.append(text(ab_end, cy + 5, "Abbrechen", 14, PRIMARY, 500, "end"))
    return out


# ---------------------------------------------------------------------------
# 7) Datums-Picker (Android-Plattform-DatePickerDialog mit Fossify-Grün)
# ---------------------------------------------------------------------------
def scene_date_picker():
    out = editor_body()
    out.append(rect(0, 0, 412, 915, "#000000", 0, f'fill-opacity="{SCRIM}"'))
    dw, dh = 384.0, 476.0
    dx = (412.0 - dw) / 2.0
    dy = 219.0
    out.append(rect(dx, dy, dw, dh, DIALOG_BG, 28, 'filter="url(#dialogShadow)"'))
    out.append(text(dx + 24, dy + 34, "Datum auswählen", 14, PRIMARY, 500))
    out.append(text(dx + 24, dy + 74, "Dezember 2026", 18, TEXT, 500))
    out.append(icon("chevron_left", dx + dw - 74, dy + 68, 24, TEXT))
    out.append(icon("chevron_right", dx + dw - 26, dy + 68, 24, TEXT))

    for i, letter in enumerate(["M", "D", "M", "D", "F", "S", "S"]):
        out.append(text(dx + 24 + (i + 0.5) * 48, dy + 104, letter, 12, TEXT_SECONDARY, 500, "middle"))

    grid_top = dy + 116.0
    for idx, (day, in_month) in enumerate(december_cells()):
        r, c = divmod(idx, 7)
        cx = dx + 24 + (c + 0.5) * 48
        cy = grid_top + r * 48 + 24
        if in_month and day == 9:
            out.append(circle(cx, cy, 18, PRIMARY))
            out.append(text(cx, cy + 5, str(day), 14, ON_PRIMARY, 500, "middle"))
        else:
            out.append(
                text(cx, cy + 5, str(day), 14, TEXT, 400, "middle", opacity=None if in_month else 0.38)
            )

    base_y = dy + 441
    ok_end = dx + dw - 24
    out.append(text(ok_end, base_y, "OK", 14, PRIMARY, 500, "end"))
    cancel_end = ok_end - text_width("OK", 14, 500) - 32
    out.append(text(cancel_end, base_y, "Abbrechen", 14, PRIMARY, 500, "end"))
    return out


# ---------------------------------------------------------------------------
# 8) Uhrzeit-Picker (Android/M3-TimePickerDialog mit 24h-Zifferblatt)
# ---------------------------------------------------------------------------
def scene_time_picker():
    out = editor_body()
    out.append(rect(0, 0, 412, 915, "#000000", 0, f'fill-opacity="{SCRIM}"'))
    dw, dh = 348.0, 502.0
    dx = 32.0
    dy = 206.0
    cx = 206.0
    out.append(rect(dx, dy, dw, dh, DIALOG_BG, 28, 'filter="url(#dialogShadow)"'))
    out.append(text(dx + 24, dy + 34, "Uhrzeit auswählen", 14, PRIMARY, 500))

    # Stunden-/Minutenfelder + Toggle
    fy = dy + 52.0
    out.append(rect(118, fy, 72, 64, "#A3E1CA", 8))
    out.append(text(154, fy + 46, "10", 40, ON_CONTAINER, 400, "middle"))
    out.append(text(206, fy + 45, ":", 40, TEXT, 400, "middle"))
    out.append(rect(222, fy, 72, 64, "#EFFAF3", 8))
    out.append(text(258, fy + 46, "00", 40, TEXT, 400, "middle"))
    out.append(text(154, dy + 136, "Stunde", 12, PRIMARY, 500, "middle"))
    out.append(text(258, dy + 136, "Minute", 12, TEXT_SECONDARY, 500, "middle"))
    out.append(rect(136, dy + 143, 36, 3, PRIMARY, 1.5))

    # 2:1-Zifferblatt

    cy = dy + 322.0
    out.append(circle(cx, cy, 108, "#CFEFDF"))
    sel_angle = math.radians(300.0)
    sel_x = cx + 86.0 * math.sin(sel_angle)
    sel_y = cy - 86.0 * math.cos(sel_angle)
    hand_x = cx + 66.0 * math.sin(sel_angle)
    hand_y = cy - 66.0 * math.cos(sel_angle)
    out.append(line(cx, cy, hand_x, hand_y, PRIMARY, 2))
    out.append(circle(cx, cy, 5, PRIMARY))

    for hour in range(1, 13):
        a = math.radians(hour * 30.0)
        px = cx + 86.0 * math.sin(a)
        py = cy - 86.0 * math.cos(a)
        if hour == 10:
            out.append(circle(px, py, 18, PRIMARY))
            out.append(text(px, py + 5.3, str(hour), 15, ON_PRIMARY, 500, "middle"))
        else:
            out.append(text(px, py + 5.3, str(hour), 15, TEXT, 500, "middle"))
    inner = ["00", "13", "14", "15", "16", "17", "18", "19", "20", "21", "22", "23"]
    for idx, label in enumerate(inner):
        a = math.radians(idx * 30.0)
        px = cx + 49.0 * math.sin(a)
        py = cy - 49.0 * math.cos(a)
        out.append(
            f'<text x="{n(px)}" y="{n(py + 4.3)}" font-size="12" font-weight="500" fill="{TEXT}" '
            f'text-anchor="middle" paint-order="stroke" stroke="#CFEFDF" stroke-width="3">'
            f"{label}</text>"
        )

    base_y = dy + 469
    ok_end = dx + dw - 24
    out.append(text(ok_end, base_y, "OK", 14, PRIMARY, 500, "end"))
    cancel_end = ok_end - text_width("OK", 14, 500) - 32
    out.append(text(cancel_end, base_y, "Abbrechen", 14, PRIMARY, 500, "end"))
    return out


# ---------------------------------------------------------------------------
# 9) Anmeldung / Einrichtung für omp-web (Fossify-Stil, App-Icon)
# ---------------------------------------------------------------------------
def scene_login():
    out = [rect(0, 0, 412, 915, BACKGROUND)]
    out.append(rect(0, 0, 412, 260, PRIMARY_CONTAINER))
    out.append(status_bar(ON_CONTAINER))

    # Fossify-Launcher-Icon: grüne Fläche + weißes Kalender-Glyph
    out.append(rect(162, 74, 88, 88, ICON_BG, 22))
    scale = 0.23
    tx = 206 - 256 * scale
    ty = 118 - 256 * scale
    out.append(
        f'<path d="{LAUNCHER_GLYPH_PATH}" fill="#FFFFFF" '
        f'transform="translate({n(tx)} {n(ty)}) scale({scale})"/>'
    )
    out.append(text(206, 204, "OMP Kalender", 26, ON_CONTAINER, 500, "middle"))
    out.append(text(206, 228, "Companion für omp-web", 14, "#1F4A3C", 400, "middle"))

    out.append(text(24, 366, "Mit omp-web anmelden", 18, TEXT, 500))

    out.append(text(24, 402, "omp-web-Adresse", 12, TEXT_SECONDARY))
    out.append(text(24, 430, "https://kalender.example.com", 17, TEXT))
    out.append(line(24, 442, 388, 442, INPUT_LINE, 1.5))

    out.append(text(24, 486, "Benutzername", 12, TEXT_SECONDARY))
    out.append(text(24, 514, "omp", 17, TEXT))
    out.append(line(24, 526, 388, 526, INPUT_LINE, 1.5))

    out.append(text(24, 570, "Passwort", 12, TEXT_SECONDARY))
    out.append(text(24, 598, "••••••••", 17, TEXT, 400, "start", letter_spacing=1.5))
    out.append(icon("visibility", 370, 592, 24, "#6B6B6B"))
    out.append(line(24, 610, 348, 610, INPUT_LINE, 1.5))

    out.append(rect(24, 644, 364, 50, PRIMARY, 25))
    out.append(text(206, 674.8, "Anmelden", 15, ON_PRIMARY, 500, "middle"))

    out.append(
        text(206, 724, "Der Kalender wird pro omp-web-Konto gespeichert.", 12, TEXT_SECONDARY, 400, "middle")
    )
    out.append(
        text(
            206, 748, "Sitzung über /api/web-access/login · Termine über /api/calendar",
            10.5, TEXT_MUTED, 400, "middle",
        )
    )
    return out


# ---------------------------------------------------------------------------
# 10) ICS-Import (Server-Vorschau als Fossify-AlertDialog)
# ---------------------------------------------------------------------------
def scene_ics_import():
    out = [rect(0, 0, 412, 915, BACKGROUND)]
    out.extend(scene_month_body(include_fab=True))
    out.append(rect(0, 0, 412, 915, "#000000", 0, f'fill-opacity="{SCRIM}"'))

    w = 372.0
    x = 20.0
    pad = 24.0
    text_x = x + 30.0
    text_w = x + w - 24.0 - text_x  # 318
    skipped = "Doppelt – Urlaubstage (2) (bereits vorhanden)"
    skipped_lines = wrap_lines(skipped, text_w, 13, 400)
    discarded = "Erinnerungen 2 · Teilnehmer 4"
    warn_text = "1 Termin aus fremder Zeitzone – bitte prüfen"
    warn_lines = wrap_lines(warn_text, 266.0, 13, 500)
    card_h = max(44.0, len(warn_lines) * 18.0 + 22.0)

    cursor = 166.0
    head1 = cursor + 12.0
    lines1 = cursor + 32.0
    cursor = lines1 + (len(skipped_lines) - 1) * 19.0 + 6.0
    head2 = cursor + 12.0
    line2 = cursor + 32.0
    cursor = line2 + 6.0
    card_y = cursor + 4.0
    btn_top = card_y + card_h + 16.0
    btn_center = btn_top + 24.0
    h = btn_top + 48.0 + 12.0
    y0 = round((915.0 - h) / 2.0)

    out.append(rect(x, y0, w, h, DIALOG_BG, 28, 'filter="url(#dialogShadow)"'))
    out.append(text(x + pad, y0 + 46, "Termine importieren", 20, TEXT, 500))

    # Dateizeile
    out.append(rect(x + pad, y0 + 62, 40, 40, PRIMARY_CONTAINER, 10))
    out.append(icon("description", x + pad + 20, y0 + 82, 22, ON_CONTAINER))
    out.append(text(x + pad + 52, y0 + 80, "urlaub-2027.ics", 15, TEXT, 500))
    out.append(text(x + pad + 52, y0 + 99, "12,4 KB · ICS-Datei", 12, TEXT_SECONDARY))
    out.append(line(x + pad, y0 + 120, x + w - pad, y0 + 120, HAIRLINE, 1))

    # Vorschau-Anzahl
    out.append(icon("check_circle", x + 34, y0 + 146, 20, PRIMARY))
    out.append(text(x + 52, y0 + 151.5, "3 Termine würden importiert", 15, TEXT, 500))

    out.append(text(text_x, y0 + head1, "Übersprungen", 12, TEXT_SECONDARY, 500))
    for i, ln in enumerate(skipped_lines):
        out.append(text(text_x, y0 + lines1 + i * 19, ln, 13, TEXT))
    out.append(text(text_x, y0 + head2, "Verworfene Formate", 12, TEXT_SECONDARY, 500))
    out.append(text(text_x, y0 + line2, discarded, 13, TEXT))

    # Warnkarte
    out.append(rect(x + pad, y0 + card_y, w - 2 * pad, card_h, EVENT_WARNING, 12, 'fill-opacity="0.12"'))
    out.append(icon("warning", x + 38, y0 + card_y + 24, 18, EVENT_WARNING))
    for i, ln in enumerate(warn_lines):
        out.append(text(x + 62, y0 + card_y + 21 + i * 18, ln, 13, TEXT, 500))

    # Buttons
    btn_y = y0 + btn_center + 5
    import_end = x + w - pad
    out.append(text(import_end, btn_y, "Importieren", 14, PRIMARY, 700, "end"))
    cancel_end = import_end - text_width("Importieren", 14, 700) - 28
    out.append(text(cancel_end, btn_y, "Abbrechen", 14, PRIMARY, 500, "end"))
    return out


# ---------------------------------------------------------------------------
# SVG-Rahmen, Validierung und Ausgabe
# ---------------------------------------------------------------------------
DEFS = (
    "<defs>"
    '<filter id="fabShadow" x="-40%" y="-40%" width="180%" height="180%">'
    '<feGaussianBlur in="SourceAlpha" stdDeviation="2.6" result="b"/>'
    '<feOffset in="b" dx="0" dy="2" result="o"/>'
    '<feComponentTransfer in="o" result="s"><feFuncA type="linear" slope="0.32"/></feComponentTransfer>'
    '<feMerge><feMergeNode in="s"/><feMergeNode in="SourceGraphic"/></feMerge>'
    "</filter>"
    '<filter id="dialogShadow" x="-30%" y="-30%" width="160%" height="170%">'
    '<feGaussianBlur in="SourceAlpha" stdDeviation="9" result="b"/>'
    '<feOffset in="b" dx="0" dy="5" result="o"/>'
    '<feComponentTransfer in="o" result="s"><feFuncA type="linear" slope="0.28"/></feComponentTransfer>'
    '<feMerge><feMergeNode in="s"/><feMergeNode in="SourceGraphic"/></feMerge>'
    "</filter>"
    "</defs>"
)


def wrap_svg(parts):
    body = "\n".join(parts)
    return (
        '<svg xmlns="http://www.w3.org/2000/svg" width="412" height="915" viewBox="0 0 412 915" '
        'font-family="Roboto, \'Noto Sans\', \'Inter\', Arial, sans-serif">\n'
        f"{DEFS}\n{body}\n</svg>\n"
    )


SCENES = [
    ("month", "Monatsansicht", "scene_month"),
    ("week", "Wochenansicht", "scene_week"),
    ("day", "Tagesansicht", "scene_day"),
    ("agenda", "Ereignisliste (Agenda)", "scene_agenda"),
    ("view-switch", "Ansicht wechseln", "scene_view_switch"),
    ("event-editor", "Termin bearbeiten", "scene_event_editor"),
    ("delete-confirm", "Löschbestätigung", "scene_delete_confirm"),
    ("date-picker", "Datumsauswahl", "scene_date_picker"),
    ("time-picker", "Uhrzeitauswahl", "scene_time_picker"),
    ("login", "Anmeldung / Einrichtung", "scene_login"),
    ("ics-import", "ICS-Import", "scene_ics_import"),
]

INDEX_MD = """# Design-Previews – OMP Kalender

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
"""


def validate_svg(path):
    raw = path.read_text(encoding="utf-8")
    root = ET.fromstring(raw)
    assert root.tag == "{http://www.w3.org/2000/svg}svg", path.name
    assert root.get("width") == "412" and root.get("height") == "915", path.name
    assert root.get("viewBox") == "0 0 412 915", path.name
    forbidden_tags = {"script", "foreignObject", "animate", "animateTransform", "animateMotion", "set", "image", "use"}
    for el in root.iter():
        local = el.tag.split("}")[-1]
        assert local not in forbidden_tags, f"{path.name}: <{local}>"
        for key, value in el.attrib.items():
            lk = key.split("}")[-1]
            assert lk not in ("href", "src"), f"{path.name}: {lk}=... nicht erlaubt"
            assert "http://" not in value and "https://" not in value, f"{path.name}: externe URL in {lk}"
    lowered = raw.lower()
    assert "<script" not in lowered and "<foreignobject" not in lowered, path.name
    assert 'href="http' not in lowered and "xlink:href" not in lowered, path.name
    text_count = sum(1 for el in root.iter() if el.tag.split("}")[-1] == "text")
    return text_count


def main():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    namespace = globals()
    written = []
    for slug, _label, func_name in SCENES:
        parts = namespace[func_name]()
        svg = wrap_svg(parts)
        path = OUT_DIR / f"{slug}.svg"
        path.write_text(svg, encoding="utf-8", newline="\n")
        texts = validate_svg(path)
        written.append((slug, len(svg.splitlines()), texts))
    index_path = OUT_DIR / "index.md"
    index_path.write_text(INDEX_MD, encoding="utf-8", newline="\n")
    print(f"{len(written)} SVGs + index.md geschrieben nach {OUT_DIR}")
    for slug, lines, texts in written:
        print(f"  {slug}.svg  ({lines} Zeilen, {texts} Textknoten)")


if __name__ == "__main__":
    main()
