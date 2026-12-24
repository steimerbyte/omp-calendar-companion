# OMP Kalender – Marke & App-Icon

Eigenständige Marke für **OMP Kalender** (Android-Companion für omp-web): Indigo als
Primärfarbe, warmes Apricot als Akzent, Papierweiß als Träger. Keine Übernahme fremder
Kalender-Glyphen oder Grünpaletten; kein Text im Icon.

## Farbpalette

| Rolle | Hex | Verwendung / Kontrast |
|---|---|---|
| Primary – Indigo | `#3D42D9` | FAB, Buttons, „Heute“-Marker, aktive Zustände; Weiß darauf 7,05:1 |
| Primary Dark | `#23267A` | Gedrückte Zustände, dunkle Flächen, Alternativ-Kopfzeile; Weiß darauf 12,89:1 |
| Primary Light – Periwinkle | `#A9ADFF` | Sekundär-Akzent, Falte im Icon, dunkles Theme; auf Ink 8,46:1 |
| Primary Container | `#E4E5FF` | Suchleiste, Top-Bars, Uhrzifferblatt; Ink darauf 14,19:1 |
| Accent – Apricot | `#FF9E55` | Kopfzeile + „Heute“-Feld im Icon, Highlights auf dunklem Grund; auf Night 7,42:1 |
| Accent Dark | `#B45309` | Akzenttext/-icons auf hellem Grund; auf Paper 4,71:1 |
| Ink | `#151633` | Primärtext auf hell; auf Paper `#F7F7FF` 16,50:1 |
| Paper | `#F7F7FF` | Blattfläche im Icon, helle Kartenflächen |
| Night (Verlauf) | `#1B1D5E` | Tiefster Verlaufspunkt; Icon-Hintergrund `#4A50EA → #3438C4 → #1B1D5E` |
| Muted Text | `#5E6086` | Sekundärtext; auf Weiß 6,01:1 |

- **Dark Theme:** Fläche `#151633` / `#1B1D5E`, Primärtext und Icons `#A9ADFF` oder
  `#FFFFFF`, Akzent `#FF9E55`, Container `#23267A`.
- **Light Theme:** Fläche `#FFFFFF` / `#F7F7FF`, Text `#151633`, Primär `#3D42D9`,
  Container `#E4E5FF`, Akzenttext `#B45309`.
- Apricot `#FF9E55` ist auf Weiß nur dekorativ (2,04:1) – für Text und Icons auf hellem
  Grund `#B45309` verwenden.

## Motiv

„Gefaltetes Kalenderblatt“: weißes Papierblatt mit abgeschnittener, nach innen geklappter
Ecke unten rechts (`#A9ADFF`), apricotfarbener Kopfzeile (`#FF9E55`) und 2×2-Tagfeldern
(das erste Feld apricot als „heute“, die drei übrigen indigo). Der Verlaufshintergrund
(`#4A50EA → #3438C4 → #1B1D5E`) gibt Tiefe; die Silhouette bleibt bei 48 px klar lesbar.
Das Motiv liegt vollständig in der 66-dp-Safe-Zone (max. Radius 32,2 von 33 um 54,54).

## Dateien

- `docs/brand/omp-calendar-logo.svg` – Master: 512×512, abgerundete Kachel (432×432,
  r=100) mit 40 px Rand.
- `docs/brand/omp-calendar-icon.svg` – quadratisches Vollflächen-Icon (512×512,
  72er-Ausschnitt des Adaptive-Canvas).
- `app/src/main/res/drawable/ic_launcher_background.xml` – 108×108-Vector mit linearem
  Verlauf (`aapt:attr`, API 24+).
- `app/src/main/res/drawable/ic_launcher_foreground.xml` – 108×108-Vector, Motiv in der
  Safe-Zone.
- `app/src/main/res/drawable/ic_launcher_monochrome.xml` – einfarbige Variante
  (evenOdd-Aussparungen) für Themed Icons.
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml` –
  Adaptive-Icon-Verknüpfung.
- `app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` und
  `ic_launcher_round.png` – Legacy-Fallbacks (48/72/96/144/192 px); kein
  Raster-Foreground, da das Projekt Vektoren nutzt.
- `app/src/main/ic_launcher-playstore.png` – 512×512-Vollflächen-Icon für den Store.
- `docs/previews/` – alle 11 Previews + Index auf OMP-Palette und neues Icon umgestellt
  (`scripts/render_previews.py`); Event-Chips behalten die 5 omp-web-Presets.

## Manifest- und Theme-Hinweise (nicht in diesem Auftrag geändert)

- Aktives Icon: `application android:icon`/`roundIcon` zeigt auf `@mipmap/ic_launcher`;
  der einzige standardmäßig aktive Alias `SplashActivity.Green` (`enabled="true"`) nutzt
  ebenfalls `@mipmap/ic_launcher` → das neue Icon ist sofort aktiv.
- Farbschalter: 19 deaktivierte Activity-Aliase `SplashActivity.Red` …
  `SplashActivity.Grey_black` verweisen auf `@mipmap/ic_launcher_<farbe>`; deren
  `mipmap-anydpi-v26/ic_launcher_<farbe>.xml` nutzen weiterhin `@color/md_*_700` als
  Hintergrund und das neue gemeinsame Foreground/Monochrome. `SimpleActivity.kt` listet
  dieselben Ressourcen. Empfehlung für den Core-Worker: Farb-Aliase entfernen oder auf
  die OMP-Palette abbilden; `roundIcon` optional auf `@mipmap/ic_launcher_round`
  umstellen.
- `values*/colors.xml`, Kotlin, Manifest und Gradle wurden nicht angefasst.
