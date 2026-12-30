#!/usr/bin/env python3
"""Erzeugt die Symbole der App aus Phosphor Icons (Stil „duotone“, MIT-Lizenz).

Aufruf:  python3 werkzeuge/symbole.py <ordner mit phosphor-icons/core>/assets/duotone

Holen:   npm pack @phosphor-icons/core && tar xzf phosphor-icons-core-*.tgz
         -> package/assets/duotone

Schreibt:
- app/src/main/java/.../ui/symbole/Symbole.kt     Bedien-Symbole als ImageVector (Compose)
- app/src/main/java/.../ui/symbole/Bildsymbole.kt Zuordnung Emoji -> Zeichnung (R.drawable)
- app/src/main/res/drawable/sym_*.xml             Zeichnungen für Bilder (auch Widgets)

Die App speichert weiter Emojis als Schlüssel (Server, ältere Fassungen), zeigt aber
überall die gezeichneten Symbole. Unbekannte Emojis bekommen ein Ersatzsymbol.
"""
import os
import re
import sys

WURZEL = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PAKET = os.path.join(WURZEL, "app/src/main/java/de/gamingdoodz/familienzeit/ui/symbole")
DRAWABLE = os.path.join(WURZEL, "app/src/main/res/drawable")

# Bedien-Symbole: Name in Symbole -> Phosphor-Name
BEDIEN = {
    "Plus": "plus", "Zurueck": "arrow-left", "Schliessen": "x", "Weiter": "caret-right",
    "Tag": "calendar-blank", "Woche": "columns", "Planer": "users-three", "Monat": "calendar-dots",
    "Liste": "list-bullets", "Heute": "calendar-dot", "Familie": "users-three",
    "Einstellungen": "gear-six", "Ort": "map-pin", "Uhr": "clock", "Notiz": "note",
    "Lupe": "magnifying-glass", "Glocke": "bell", "GlockeAus": "bell-slash", "Sonne": "sun",
    "Haken": "check", "Warnung": "warning", "Loeschen": "trash",
    "Zurueckholen": "arrow-counter-clockwise", "Wiederholen": "repeat", "Auto": "car-profile",
    "Stift": "pencil-simple", "Bearbeiten": "pencil-simple", "Mikrofon": "microphone", "Stopp": "stop", "Vorlage": "lightning",
    "Person": "user", "Kinder": "smiley", "Sanduhr": "hourglass-medium", "Mond": "moon",
    "Einkauf": "shopping-cart-simple", "Schloss": "lock-simple", "Listen": "list-checks",
    "Kopieren": "copy", "Teilen": "share-network", "Schluessel": "key", "PersonPlus": "user-plus",
    "Krone": "crown-simple", "Verlassen": "sign-out", "Einfuegen": "clipboard-text",
    "WhatsApp": "whatsapp-logo", "Link": "link", "Neu": "arrows-clockwise", "Wolke": "cloud",
    "Kamera": "camera", "Galerie": "images", "Torte": "cake", "Handy": "device-mobile",
    "Kind": "smiley", "Stern": "star", "Telefon": "phone", "Pin": "push-pin", "Sirene": "siren",
    "Herz": "heart", "Essen": "fork-knife", "Aufgaben": "check-circle", "Konfetti": "confetti",
    "Pokal": "trophy", "Kalender": "calendar-dots", "Blatt": "leaf",
    "Wand": "monitor", "Info": "info", "QrCode": "qr-code", "Scannen": "scan", "Bildschirm": "monitor", "AugeZu": "eye-slash",
    "Geschenk": "gift", "Wuerfel": "dice-five", "Ballon": "balloon", "Muell": "recycle", "Post": "envelope-simple", "Menue": "list", "Frage": "question", "Idee": "lightbulb",
    "Importieren": "tray-arrow-down", "Exportieren": "tray-arrow-up", "Sicherung": "clock-counter-clockwise", "Datei": "file-text", "Drucker": "printer",
    "Ordner": "folder", "OrdnerPlus": "folder-plus", "Haus": "house", "Rucksack": "backpack", "Kacheln": "squares-four", "Auge": "eye",
    "Hoch": "arrow-up", "Runter": "arrow-down", "Rechts": "arrow-right", "MinusKreis": "minus-circle", "PlusKreis": "plus-circle",
    "Widget": "layout", "Computer": "laptop", "Abstimmen": "chart-bar-horizontal",
}

# Emoji (ohne Variantenzeichen FE0F) -> Phosphor-Name
EMOJI = {
    # Sport und Freizeit
    "⚽": "soccer-ball", "🏀": "basketball", "🎾": "tennis-ball", "🏐": "volleyball",
    "🤸": "person-arms-spread", "🏊": "person-simple-swim", "🏃": "person-simple-run",
    "🚲": "bicycle", "🐴": "horse", "🥋": "person-simple-tai-chi", "🩰": "sneaker-move",
    "🎹": "piano-keys", "🎸": "guitar", "🎻": "music-notes-simple", "🎵": "music-note",
    "🎶": "music-notes", "🎤": "microphone-stage", "🎨": "palette", "🎮": "game-controller",
    "🎭": "mask-happy", "🎬": "film-slate", "🎪": "ticket", "🏆": "trophy", "🎯": "target",
    # Schule und Kita
    "📚": "books", "📖": "book-open", "🏫": "chalkboard-teacher", "🎒": "backpack",
    "🧸": "puzzle-piece", "🚌": "bus", "📜": "scroll", "✏️": "pencil-simple", "🎓": "graduation-cap",
    # Gesundheit
    "🩺": "stethoscope", "🦷": "tooth", "🪥": "tooth", "💉": "syringe", "👓": "eyeglasses",
    "💊": "pill", "🏥": "hospital", "🩸": "drop", "🚑": "ambulance", "🤱": "baby",
    # Familie und Feiern
    "🎂": "cake", "🍰": "cake", "🧁": "chef-hat", "🎉": "confetti", "🎁": "gift", "🎈": "balloon",
    "🎄": "tree-evergreen", "🎅": "gift", "🐣": "egg", "🎆": "shooting-star", "🏮": "lamp-pendant",
    "💇": "scissors", "⛪": "church", "💼": "briefcase", "👨‍👩‍👧": "users-three",
    "👨‍👩‍👧‍👦": "users-four", "🧑‍🤝‍🧑": "users", "👥": "users", "👵": "hand-heart", "👴": "hand-heart",
    "👶": "baby", "🍼": "baby-carriage",
    # Unterwegs
    "🚗": "car-profile", "🚕": "taxi", "🚓": "police-car", "🚂": "train", "✈️": "airplane-tilt",
    "🏖️": "island", "⛺": "tent", "🧳": "suitcase-rolling", "🛏️": "bed", "🦁": "paw-print",
    "🏛️": "bank", "🏦": "bank", "🏰": "castle-turret", "🛝": "park", "🚀": "rocket",
    "📍": "map-pin",
    # Haushalt
    "🛒": "shopping-cart-simple", "🍽️": "fork-knife", "🧹": "broom", "🧽": "spray-bottle",
    "🗑️": "trash", "♻️": "recycle", "📰": "newspaper", "🍾": "wine", "🛋️": "couch", "🔋": "battery-full", "🚛": "truck", "👕": "t-shirt", "🧦": "sock", "👟": "sneaker",
    "🐕": "dog", "🐶": "dog", "🐈": "cat", "🐱": "cat", "🐾": "paw-print", "🐹": "paw-print",
    "🐇": "rabbit", "🐰": "rabbit", "🐟": "fish", "🐠": "fish", "🐦": "bird", "🐮": "cow",
    "🦋": "butterfly", "🐞": "bug-beetle", "🪴": "potted-plant", "🌱": "plant", "🌿": "leaf",
    "🍀": "clover", "🌻": "flower", "🌸": "flower-tulip", "🌲": "tree", "🌳": "tree",
    "🚿": "shower", "🛁": "bathtub", "🚽": "toilet", "🪟": "spray-bottle", "🔧": "wrench",
    "🔑": "key", "🏠": "house", "🏡": "house-line", "✉️": "envelope-simple", "📞": "phone",
    "📶": "wifi-high", "💳": "credit-card", "🧾": "receipt", "📄": "file-text", "📏": "ruler",
    "🧴": "hand-soap", "🧊": "snowflake",
    # Essen
    "🥐": "coffee", "☕": "coffee", "🍝": "bowl-food", "🍲": "bowl-steam", "🍛": "bowl-steam",
    "🍚": "bowl-food", "🥣": "bowl-food", "🥗": "leaf", "🍕": "pizza", "🍔": "hamburger",
    "🍟": "hamburger", "🌭": "hamburger", "🌮": "hamburger", "🌯": "hamburger", "🥙": "hamburger",
    "🥪": "bread", "🥖": "bread", "🍞": "bread", "🍗": "bone", "🥩": "knife", "🍖": "fire",
    "🍣": "fish-simple", "🌶️": "pepper", "🥞": "cookie", "🧇": "cookie", "🍫": "cookie",
    "🍪": "cookie", "🍳": "cooking-pot", "🥘": "cooking-pot", "🥔": "cooking-pot", "🥧": "pizza",
    "🧀": "cheese", "🥦": "carrot", "🥕": "carrot", "🍎": "orange-slice", "🍊": "orange",
    "🍓": "cherries", "🍒": "cherries", "🧃": "pint-glass", "🥤": "pint-glass", "🍦": "ice-cream",
    "🥚": "egg",
    # Zeichen
    "⭐": "star", "✅": "check-circle", "✓": "check", "✔️": "check", "📌": "push-pin",
    "📅": "calendar-dots", "📆": "calendar", "📋": "clipboard-text", "📝": "note-pencil",
    "🔁": "repeat", "🔎": "magnifying-glass", "🔍": "magnifying-glass", "💭": "cloud",
    "🤷": "question", "👈": "hand-pointing", "☀️": "sun", "🌙": "moon", "🌈": "rainbow",
    "❤️": "heart", "❤": "heart", "⚠️": "warning", "☠️": "skull", "🚨": "siren",
    "⚡": "lightning", "👑": "crown", "👸": "crown", "🤴": "crown", "🙂": "smiley",
    "😀": "smiley", "😉": "smiley-wink", "😎": "sunglasses", "🤖": "robot", "👻": "ghost",
    "👽": "alien", "⏳": "hourglass-medium", "⏰": "alarm",
    # Tiere ohne eigene Zeichnung (ältere Personensymbole)
    "🦊": "paw-print", "🐻": "paw-print", "🐼": "paw-print", "🐨": "paw-print", "🐯": "paw-print",
    "🐸": "paw-print", "🐵": "paw-print", "🦄": "sparkle", "🐢": "paw-print", "🐬": "fish",
    "🦖": "paw-print",
}
# Menschen: bei Personen der Buchstabe, sonst (z. B. „Babysitter“ in Infos) eine Figur
for _m in ["👧", "👦", "🧒", "👩", "👨", "🧑", "👱‍♀️", "👱", "🧔", "👩‍🦰", "👨‍🦱"]:
    EMOJI.setdefault(_m, "user")

# Menschen-Emojis: bei Personen wird stattdessen der Anfangsbuchstabe gezeigt.
MENSCHEN = ["👧", "👦", "🧒", "👩", "👨", "🧑", "👱‍♀️", "👱", "🧔", "👩‍🦰", "👨‍🦱"]

ERSATZ = "sparkle"


# Symbole, deren zweiter Farbton ein Quadrat ist: einfarbig zeichnen (Kev fand den Fleck komisch)
OHNE_FLECK = {"Plus", "Haken", "Schliessen", "Menue"}

PLUS_RUND = "M224,128a12,12,0,0,1-12,12H140v72a12,12,0,0,1-24,0V140H44a12,12,0,0,1,0-24h72V44a12,12,0,0,1,24,0v72h72A12,12,0,0,1,224,128Z"


def lesen(ordner, name):
    pfad = os.path.join(ordner, f"{name}-duotone.svg")
    with open(pfad, encoding="utf-8") as f:
        svg = f.read()
    if re.search(r"<(circle|rect|line|poly|ellipse)", svg):
        raise SystemExit(f"{name}: nur <path> wird unterstützt")
    pfade = []
    for m in re.finditer(r'<path d="([^"]+)"( opacity="([0-9.]+)")?', svg):
        pfade.append((m.group(1), float(m.group(3)) if m.group(3) else 1.0))
    if not pfade:
        raise SystemExit(f"{name}: keine Pfade")
    return pfade


def kotlin_name(name):
    return "sym_" + name.replace("-", "_")


def schluessel(emoji):
    return emoji.replace("️", "")


def kt_escape(s):
    out = []
    for c in s:
        cp = ord(c)
        if cp < 0x7f and c not in '"\\$':
            out.append(c)
        elif cp > 0xffff:
            cp -= 0x10000
            out.append(f"\\u{0xd800 + (cp >> 10):04x}\\u{0xdc00 + (cp & 0x3ff):04x}")
        else:
            out.append(f"\\u{cp:04x}")
    return '"' + "".join(out) + '"'


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    ordner = sys.argv[1]

    # Zeichnungen
    for alt in os.listdir(DRAWABLE):
        if alt.startswith("sym_") and alt.endswith(".xml"):
            os.remove(os.path.join(DRAWABLE, alt))
    noetig = sorted(set(EMOJI.values()) | {ERSATZ})
    for name in noetig:
        pfade = lesen(ordner, name)
        if name in ("check", "plus", "x"):
            pfade = [(d, a) for d, a in pfade if a >= 1]  # ohne helles Quadrat dahinter
        zeilen = [
            '<?xml version="1.0" encoding="utf-8"?>',
            "<!-- Phosphor Icons (phosphoricons.com), MIT-Lizenz -->",
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
            '    android:width="24dp" android:height="24dp"',
            '    android:viewportWidth="256" android:viewportHeight="256">',
        ]
        for d, alpha in pfade:
            a = f' android:fillAlpha="{alpha:g}"' if alpha < 1 else ""
            zeilen.append(f'    <path android:fillColor="#FF000000"{a} android:pathData="{d}"/>')
        zeilen.append("</vector>")
        with open(os.path.join(DRAWABLE, kotlin_name(name) + ".xml"), "w", encoding="utf-8") as f:
            f.write("\n".join(zeilen) + "\n")

    # Bildsymbole.kt
    eintraege = sorted({schluessel(e): n for e, n in EMOJI.items()}.items())
    z = [
        "package de.gamingdoodz.familienzeit.ui.symbole",
        "",
        "import de.gamingdoodz.familienzeit.R",
        "",
        "// Erzeugt von werkzeuge/symbole.py – nicht von Hand ändern.",
        "// Zeichnungen: Phosphor Icons (phosphoricons.com), MIT-Lizenz, Stil „duotone“.",
        "",
        "/** Zuordnung der gespeicherten Emojis zu gezeichneten Symbolen. */",
        "internal object BildsymbolTabelle {",
        f"    val ersatz: Int get() = R.drawable.{kotlin_name(ERSATZ)}",
        "",
        "    val menschen: Set<String> = setOf(",
    ]
    for e in MENSCHEN:
        z.append(f"        {kt_escape(schluessel(e))},")
    z += ["    )", "", "    fun zeichnung(schluessel: String): Int? = when (schluessel) {"]
    for e, n in eintraege:
        z.append(f"        {kt_escape(e)} -> R.drawable.{kotlin_name(n)}")
    z += ["        else -> null", "    }", "}", ""]
    with open(os.path.join(PAKET, "Bildsymbole.kt"), "w", encoding="utf-8") as f:
        f.write("\n".join(z))

    # Symbole.kt
    z = [
        "package de.gamingdoodz.familienzeit.ui.symbole",
        "",
        "import androidx.compose.ui.graphics.Color",
        "import androidx.compose.ui.graphics.SolidColor",
        "import androidx.compose.ui.graphics.vector.ImageVector",
        "import androidx.compose.ui.graphics.vector.addPathNodes",
        "import androidx.compose.ui.unit.dp",
        "",
        "// Erzeugt von werkzeuge/symbole.py – nicht von Hand ändern.",
        "",
        "/**",
        " * Bedien-Symbole der App: Phosphor Icons (phosphoricons.com), MIT-Lizenz, Stil „duotone“",
        " * (Umriss plus zarte Fläche). Einheitlich mit den Bildern aus [Bildsymbole].",
        " */",
        "object Symbole {",
    ]
    for name in sorted(list(BEDIEN) + ["PlusRund"]):
        if name == "PlusRund":
            # Plus ohne hellen Hintergrund, für runde gefüllte Knöpfe (einfarbig, kräftiger Strich).
            z.append("    /** Plus ohne hellen Hintergrund, für den runden Knopf (einfarbig, klar). */")
            z.append(f"    val PlusRund by lazy {{ symbol(\"PlusRund\", {kt_escape(PLUS_RUND)} to 1f) }}")
            continue
        pfade = lesen(ordner, BEDIEN[name])
        if name in OHNE_FLECK:
            # Hier wirkt die helle Duotone-Fläche (ein Quadrat hinter dem Strich) wie ein Fleck: nur der Strich
            pfade = [(d, a) for d, a in pfade if a >= 1]
        teile = ", ".join(f"{kt_escape(d)} to {a:g}f" for d, a in pfade)
        z.append(f"    val {name} by lazy {{ symbol({kt_escape(name)}, {teile}) }}")
    z += [
        "}",
        "",
        "private fun symbol(name: String, vararg pfade: Pair<String, Float>): ImageVector =",
        "    ImageVector.Builder(",
        "        name = name,",
        "        defaultWidth = 24.dp,",
        "        defaultHeight = 24.dp,",
        "        viewportWidth = 256f,",
        "        viewportHeight = 256f,",
        "    ).apply {",
        "        for ((d, alpha) in pfade) addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black), fillAlpha = alpha)",
        "    }.build()",
        "",
    ]
    with open(os.path.join(PAKET, "Symbole.kt"), "w", encoding="utf-8") as f:
        f.write("\n".join(z))
    print(f"{len(noetig)} Zeichnungen, {len(eintraege)} Emojis, {len(BEDIEN)} Bedien-Symbole")


if __name__ == "__main__":
    main()
