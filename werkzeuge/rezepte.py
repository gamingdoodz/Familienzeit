#!/usr/bin/env python3
"""
Holt die Rezepte aus dem Wikibooks-Kochbuch (de.wikibooks.org, Lizenz CC BY-SA 4.0) und schreibt sie
kompakt für die App nach app/src/main/resources/rezepte.json:

  {"quelle": ..., "lizenz": ..., "stand": "2026-12-18", "rezepte": [{"n": Name, "z": "Zutat, 500 g Zutat, …", "m": "V"}]}

Nur Rezepte mit Zutaten-Abschnitt. Zutaten werden für die Einkaufsliste vereinfacht: Wiki-Formatierung,
Klammern und Zusätze („fein gehackt“) weg, Mengen nur in g/kg/ml/l oder Stück (1/4 l → 250 ml, 20 dag → 200 g). „m“ enthält V, wenn keine
Zutat nach Fleisch oder Fisch klingt (vegetarisch), S bei höchstens 30 Minuten Zubereitungszeit, wenn angegeben.

Aufruf: python3 werkzeuge/rezepte.py ZIELDATEI
"""
import datetime
import html
import json
import re
import sys
import time
import urllib.parse
import urllib.request

API = "https://de.wikibooks.org/w/api.php"
AGENT = "FamilienZeit-Rezepte/1.0 (https://github.com/gamingdoodz/familienzeit)"


def holen(params):
    params = dict(params, format="json", formatversion="2")
    url = API + "?" + urllib.parse.urlencode(params)
    for versuch in range(5):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": AGENT})
            with urllib.request.urlopen(req, timeout=60) as r:
                return json.load(r)
        except Exception as e:  # noqa: BLE001
            print("  Fehler, nochmal:", e, file=sys.stderr)
            time.sleep(3 * (versuch + 1))
    raise SystemExit("Wikibooks nicht erreichbar")


def alle_seiten():
    """Alle Seiten „Kochbuch/…“ im Hauptnamensraum (ohne Weiterleitungen)."""
    seiten, weiter = [], {}
    while True:
        d = holen(dict(action="query", list="allpages", apprefix="Kochbuch/", apnamespace=0,
                       apfilterredir="nonredirects", aplimit="max", **weiter))
        seiten += [p["title"] for p in d["query"]["allpages"]]
        if "continue" not in d:
            return seiten
        weiter = {"apcontinue": d["continue"]["apcontinue"], "continue": d["continue"]["continue"]}


def inhalte(titel):
    for i in range(0, len(titel), 50):
        teil = titel[i:i + 50]
        d = holen(dict(action="query", prop="revisions", rvprop="content", rvslots="main", titles="|".join(teil)))
        for p in d["query"]["pages"]:
            rev = (p.get("revisions") or [{}])[0]
            text = rev.get("slots", {}).get("main", {}).get("content", "")
            yield p["title"], text
        time.sleep(0.2)


FLEISCH = re.compile(
    r"fleisch|hack|speck|schinken|salami|wurst|würst|kassler|schnitzel|steak|filet|braten|huhn|hühn|hähnchen|"
    r"pute|ente|gans|lamm|rind|schwein|kalb|wild|reh|hirsch|leber|niere|zunge|bacon|chorizo|"
    r"fisch|lachs|thunfisch|forelle|hering|kabeljau|seelachs|garnele|krabbe|shrimp|muschel|tintenfisch|sardelle|"
    r"anchovis|sardine|makrele|zander|scholle|gelatine|brühe vom|knochen|mett|frikadell|gyros|kotelett|rouladen|"
    r"geflügel|truthahn|wachtel|kaninchen|hase|beef|corned|špekáčky|lyoner|leberwurst|cevapcici",
    re.IGNORECASE,
)
# Mengen: Zahl (auch „1 1/2“, „2-3“, „200 bis 300“) mit Einheit. Gewicht und Volumen werden zu g/kg/ml/l, der Rest fällt weg.
BRUECHE = {"½": "1/2", "¼": "1/4", "¾": "3/4", "⅓": "1/3", "⅔": "2/3", "⅛": "1/8"}
ZAHLWORT = {"ein halber": "1/2", "eine halbe": "1/2", "ein halbes": "1/2", "halbe": "1/2", "halber": "1/2", "halbes": "1/2",
            "achtel": "1/8", "viertel": "1/4", "zwei": "2", "drei": "3", "vier": "4", "fünf": "5", "sechs": "6", "acht": "8", "zehn": "10"}
ZAHL = r"(?:\d+\s+\d/\d|\d+/\d|\d+(?:[.,]\d+)?)"
MENGE = re.compile(rf"^({ZAHL})(?:\s*(?:-|–|bis)\s*({ZAHL}))?\s*(.*)$", re.IGNORECASE)
MASS = {"g": ("g", 1), "gr": ("g", 1), "gramm": ("g", 1), "dag": ("g", 10), "dkg": ("g", 10), "kg": ("g", 1000), "kilo": ("g", 1000),
        "kilogramm": ("g", 1000), "ml": ("ml", 1), "milliliter": ("ml", 1), "cl": ("ml", 10), "dl": ("ml", 100), "l": ("ml", 1000),
        "ltr": ("ml", 1000), "liter": ("ml", 1000)}
MASSEINHEIT = re.compile(r"^(" + "|".join(sorted(MASS, key=len, reverse=True)) + r")\b\.?\s*", re.IGNORECASE)
# Küchenmaße und Verpackungen: für die Einkaufsliste egal
GEFAESS = re.compile(
    r"^(?:(?i:gestr|geh|gr|kl|klein|groß|gestrichen|gehäuft|kräftig|knapp|mittler|voll)(?:e[rnsm]?)?\.?\s+)*"
    r"(?:EL|TL|KL|TL-EL|Eßl|Essl|Teel|Tl|El|Eßlöffel|Esslöffel|Teelöffel|Kaffeelöffel|Löffel|Suppenlöffel|Prisen?|Msp|Msr\.sp|Messerspitzen?|Becher|"
    r"Dosen?|Pckg|Pck|Pkg|Päckchen|Packung(?:en)?|Paket|P|Btl|Beutel|Tüten?|Tütchen|Bund|Büschel|Strauch|Tassen?|Kaffeetassen?|Glas|Gläser|"
    r"Flaschen?|Fläschchen|Tuben?|Tafeln?|Rollen?|Zehen?(?:/n)?|Scheiben?(?:/n)?|Stangen?|Zweige?|Blatt|Blätter|Stengel|Stängel|Stiele?|"
    r"Handvoll|Spritzer|Schuss|Tropfen|Stich|cm|mm|Kopf|Köpfe|Knollen?|Stücke?|Stück|Stck|Stk|St|Teile?|Zentiliter|Schoppen|Pfund|Würfel|Sträußchen|Portion(?:en)?|"
    r"(?i:pkg|pck|päckchen|packung(?:en)?|dosen?|becher|bund|tassen?|scheiben?|prisen?|zehen?|gläser))(?:/n)?(?=[\s.])\.?\s*",
)
WEGWOERTER = re.compile(
    r"^(?:etwas|evtl\.?|eventuell|ggf\.?|nach belieben|nach geschmack|einige|wenige?|reichlich|noch|je|jeweils|gut|knapp|min\.?|mind\.?|ca\.?|circa|etwa|"
    r"insgesamt|zusätzliche|diverse|entspr\.?|nochmal|viele|\d+\s*x(?=\s*\d)|frisch(?:e|er|es|en)?|(?:frisch |fein |grob )?gemahlen(?:e|er|es|en)?|"
    r"in (?:\w+ )?(?:scheiben|streifen|stücke|würfel|ringe) geschnitten(?:e|er|es|en)?|gewaschene? und|bzw\.?|von|"
    r"getr\.|gem\.|gestr\.|kl\.|gr\.|mittelgr\.|klein(?:e|er|es)?|groß(?:e|er|es)?|mittelgroß(?:e|er|es)?|mittlere?|"
    r"leicht|weich(?:e|er|es)?|flüssig(?:e|er|es)?|zerlassen(?:e|er|es)?|geschmolzen(?:e|er|es)?|"
    r"ein(?:e|en|er|es)?|der|die|das|und|oder|n\.\s*b\.|x)(?=\s)\s*",
    re.IGNORECASE)
# „Saft einer halben Zitrone“, „Abgeriebene Schale von 1 Orange“: gekauft wird die Frucht
FRUCHT = re.compile(r"^(?i:(?:fein |frisch )?(?:ab)?geriebene\s+)?(?:Saft|Schale|Abrieb|Zitronenschale)(?:\s+und\s+(?:(?:ab)?geriebene\s+)?(?:Saft|Schale|Abrieb))?\s+"
                    r"(?:(?:von|vom|einer|eines|halben|unbehandelten|ungespritzten|den|der|1/2|\d+)\s+)*([A-ZÄÖÜ][\w-]+)$")
# Ab hier nur noch Zubereitung oder Erklärung
SCHLUSS = re.compile(
    r"\s+(?:(?:n\.?\s?b|z\.\s?b|bzw|ca|usw|etc|nach (?:belieben|geschmack|bedarf|wahl)|je|pro|per|wie|vom|aus (?:der|dem)|im eigenen|typ|type|"
    r"in (?:ca|feine|dünne|kleine|grobe|scheiben|streifen|stücken?|würfel|ringe)|ohne stein|mit (?:haut|möglichst)|von (?:etwa|einem|ca|je)|"
    r"(?:(?:fein|grob|frisch|mittel)\s+)?(?:gewürfelt|gehackt|gerieben|geraspelt|geschält|geschnitten|gepresst|gemahlen|getrocknet)|"
    r"der sorte|guter qualität|nicht zu|schaumig|halb rind|english style)\b|à|zu (?:je )?\d|in \d|mit \d|\d{3,4}$|\d+\s*(?:g|ml|stück)\b|(?:evtl\.?|ggf\.?|eventuell)\s|\d+\s*%|=|\+|-\s|–\s|\?).*$",
    re.IGNORECASE)
KEINE_ZUTAT = re.compile(r"=|kochzeit|kochtopf|backpapier|papierförmchen|^das grüne|^jeweils \d+$|^nach geschmack$|rezeptangabe|geeignet|folie$|fürs backblech|^(?:\d+ )?(?:el|tl|portion)$|schaumig rühren|beilage|verfügbarkeit|abzuziehen|wie gewünscht|aus papier|"
                         r"muffinblech|backofen|zahnstocher|schaschlikspieß|^für \S+ \S+$", re.IGNORECASE)
# Eigenschaftswort ohne Hauptwort („Grob gehackte“, „Rote“): davon hat beim Einkaufen niemand etwas
NUR_EIGENSCHAFT = re.compile(
    r"(?:(?:^|\s+)(?:rot|grün|gelb|weiß|schwarz|gehackt|gerieben|gewürfelt|geschält|gemischt|zerlassen|roh|frisch|trocken|süß|sauer|saur|warm|kalt|heiß|"
    r"aromatisch|fein|grob|getrocknet|gemahlen|geraspelt|ganz|weich|scharf|mittel|zart)(?:e|er|es|en|em)?)+$", re.IGNORECASE)


WEG_ZUTATEN = re.compile(r"^(?:warmes |kaltes |heißes |lauwarmes )?(?:wasser|eiswürfel|gewürze|nach wahl)$", re.IGNORECASE)
# Kein Hauptgericht (Kuchen, Soßen, Getränke …): bleibt zum Erkennen von Zutaten, kommt aber nicht als Idee
KEINE_IDEE = re.compile(
    r"kuchen|torte|tarte|keks|plätzchen|muffin|brownie|cookie|creme|crème|pudding|dessert|mousse|tiramisu|parfait|"
    r"\beis\b|sorbet|sauce|soße|sosse|\bdip\b|dressing|chutney|marmelade|konfitüre|gelee|likör|punsch|bowle|\btee\b|"
    r"kaffee|kakao|saft|smoothie|sirup|limonade|teig|\bbrot$|brötchen|zopf|ersatz|aroma|gewürz|pesto|mayonnaise|ketchup|"
    r"\bsenf\b|butter$|schaum|glasur|streusel|lebkuchen|stollen|praline|konfekt|schokolade|zucker|baiser|makrone|"
    r"waffel|strudel|schnecke|krapfen|berliner|donut|kompott|chaudeau|marzipan|nougat|karamell|bonbon|getränk|cocktail|"
    r"\bale\b|cake|speise$|grütze|kaltschale|milchshake|quarkspeise|schnitten|salsa|raita|chapati|klößchen|kochkäse|pebre|wein\b|bier\b|grog|glühwein|brühe|fond\b|würze|paste\b|essig|öl\b|salz\b|rub\b|marinade",
    re.IGNORECASE,
)


def wiki_rein(t):
    t = html.unescape(t).replace("\u00a0", " ")
    t = re.sub(r"\{\{\s*(?:Bruch|Frac)\s*\|\s*(\d+)\s*\|\s*(\d+)\s*\}\}", r" \1/\2 ", t, flags=re.IGNORECASE)
    t = re.sub(r"<ref[^>]*/>|<ref.*?</ref>", "", t, flags=re.S)
    t = re.sub(r"<[^>]+>", "", t)
    t = re.sub(r"\{\{[^{}]*\}\}", "", t)
    t = re.sub(r"\[\[(?:[^\]|]*\|)?([^\]]*)\]\]", r"\1", t)
    t = re.sub(r"\[https?://\S+\s*([^\]]*)\]", r"\1", t)
    t = t.replace("'''", "").replace("''", "")
    t = t.replace("Kochbuch/", "")
    return t


def zahl(t):
    """„1 1/2“, „1/4“, „1.500“, „2,5“ als Zahl."""
    if re.fullmatch(r"\d{1,3}\.\d{3}", t):
        return float(t.replace(".", ""))
    wert = 0.0
    for teil in t.replace(",", ".").split():
        a, _, b = teil.partition("/")
        wert += float(a) / float(b) if b and float(b) else float(a)
    return wert


def menge_text(wert, einheit):
    """Menge ohne Komma und Bruch: 0.25 l → „250 ml“, 1500 g → „1500 g“, 2000 g → „2 kg“, halbe Stücke aufgerundet."""
    if not einheit:
        return str(max(1, -int(-wert // 1)))
    gross = {"g": "kg", "ml": "l"}[einheit]
    if wert >= 1000 and wert % 1000 == 0:
        return f"{int(wert // 1000)} {gross}"
    return f"{max(1, round(wert))} {einheit}"


def zutat(zeile):
    t = wiki_rein(zeile).lstrip(" *#:;-–•\t").rstrip(" *#:;–•\t")
    for zeichen, bruch in BRUECHE.items():
        t = t.replace(zeichen, " " + bruch + " ")
    t = t.replace("⁄", "/")
    t = re.sub(r"(\d)\s*[x×]\s*(?=\d)", r"\1 x ", t)  # „2x150 g“
    t = re.sub(r"\([^)]*\)", "", t)          # Klammern weg
    t = re.sub(r"(\d),(\d)", r"\1.\2", t)    # Dezimalkomma ist kein Trennzeichen
    t = re.sub(r"\bje nach (?:gewünschter )?\w+", "", t, flags=re.IGNORECASE)
    # „Hühner- oder Gemüsebrühe“ → Gemüsebrühe
    t = re.sub(r"[A-Za-zÄÖÜäöüß]+-\s+(?:oder|und|bzw\.?)\s+(?=[A-ZÄÖÜa-zäöüß])", "", t)
    t = re.sub(r"\s+", " ", t.replace('"', "")).strip()
    t = re.sub(r"^[^:]{1,30}:\s*(?=\S)", "", t)  # „Für Gyros: Knoblauch“, „Zutat 3: 100 g …“
    if KEINE_ZUTAT.search(t):
        return []
    t = re.split(r",|;|\(| oder | und/oder | zum | für | zur | als | nach Belieben", t)[0].strip(" .:")
    t = re.sub(r"^(?:Optional|Wahlweise|Zum Beispiel|Besser|z\.\s*B\.)\s*:?\s*", "", t, flags=re.IGNORECASE)
    if not t:
        return []
    frucht = FRUCHT.match(t)
    if frucht:
        return [frucht.group(1)]
    # Menge hinten: „Kartoffeln 500g“, „Paprika 1-2“, „Butter 2 EL“
    hinten = re.match(rf"^([A-ZÄÖÜa-zäöüß][^\d]*?)\s+({ZAHL}(?:\s*-\s*{ZAHL})?\s*(?:[A-Za-zß]+\.?)?)$", t)
    if hinten and not re.search(r"\b(?:je|à|zu|typ|type|ca\.?|etwa|von|aus)$", hinten.group(1), re.IGNORECASE):
        t = hinten.group(2) + " " + hinten.group(1)
    menge = ""
    for _ in range(6):
        vorher = t
        t = WEGWOERTER.sub("", t)
        for wort, ziffer in ZAHLWORT.items():
            t = re.sub(rf"^((?:\d+ bis )?){wort}\s+", rf"\g<1>{ziffer} ", t, flags=re.IGNORECASE)
        m = MENGE.match(t)
        if m and m.group(3):
            wert, rest = zahl(m.group(2) or m.group(1)), m.group(3).lstrip(" .")
            e = None if GEFAESS.match(rest) else MASSEINHEIT.match(rest)
            if e:
                name, faktor = MASS[e.group(1).lower()]
                menge, t = menge_text(wert * faktor, name), rest[e.end():]
            elif GEFAESS.match(rest):
                t = GEFAESS.sub("", rest, count=1)
            else:
                menge, t = menge or (menge_text(wert, "") if wert else ""), rest
        else:
            # Einheit ohne lesbare Zahl davor („l Milch“)
            t = GEFAESS.sub("", re.sub(r"^(?:kg|g|ml|l|cl|dl|dag|ltr|liter)\b\.?\s+", "", t, flags=re.IGNORECASE), count=1)
        if t == vorher:
            break
    t = SCHLUSS.sub("", t).strip(" .:/*()")
    t = re.sub(r"(?:\s+(?:und|oder|mit|auch|evtl|von))+$", "", t)
    if not t or len(t) > 45 or not t[0].isalpha() or t.endswith("-") or len(t) < 2:
        return []
    if WEG_ZUTATEN.match(t):
        return []
    teile = [x.strip() for x in re.split(r"\s+(?:und|u\.)\s+|\s*&\s*", t) if x.strip()] if len(t.split()) <= 4 or re.search(r" und \d", t) else [t]
    out = []
    for i, x in enumerate(teile):
        if i > 0:  # zweiter Teil mit eigener Menge („… und 1 Knoblauchzehe“)
            out += zutat(x)
            continue
        x = WEGWOERTER.sub("", x).split("/")[0]  # „Butter/Margarine“: eins reicht
        x = NUR_EIGENSCHAFT.sub("", x).strip()   # „Paprika rot“ → Paprika, „Rote“ → nichts
        x = GEFAESS.sub("", x + " ", count=1).strip()  # übrig gebliebenes „TL“ oder „Päckchen Hefe“
        if len(x) < 2 or not x[0].isalpha() or x.endswith("-") or WEGWOERTER.fullmatch(x + " "):
            continue
        x = x[0].upper() + x[1:]
        out.append(((menge + " ") if menge else "") + x)
    return out


def zutaten_abschnitt(text):
    """Zeilen unter einer Überschrift mit „Zutaten“ bis zur nächsten gleich hohen Überschrift."""
    zeilen, drin, ebene = [], False, 0
    for z in text.splitlines():
        h = re.match(r"^(=+)\s*(.*?)\s*=+\s*$", z)
        if h:
            if drin and len(h.group(1)) <= ebene:
                break
            if not drin and "zutat" in h.group(2).lower():
                drin, ebene = True, len(h.group(1))
            continue
        if drin and re.match(r"^\s*[*#]", z):
            zeilen.append(z)
    return zeilen


def minuten(text):
    m = re.search(r"(?:Zeit|Zubereitung|Dauer)\s*=\s*([^\n|}]*)", text, re.IGNORECASE)
    if not m:
        return None
    w = m.group(1)
    h = re.search(r"(\d+(?:[.,]\d+)?)\s*(?:h|Std)", w)
    mi = re.search(r"(\d+)\s*(?:min|Min)", w)
    if not h and not mi:
        return None
    return int(float(h.group(1).replace(",", ".")) * 60 if h else 0) + (int(mi.group(1)) if mi else 0)


def main(ziel):
    seiten = [s for s in alle_seiten() if s.count("/") == 1]
    print(len(seiten), "Seiten im Kochbuch", flush=True)
    rezepte = []
    for titel, text in inhalte(seiten):
        zeilen = zutaten_abschnitt(text)
        if len(zeilen) < 2:
            continue
        name = titel.split("/", 1)[1].strip()
        if re.search(r"rezepte|übersicht|verzeichnis|liste|kategorie|vorlage|einleitung|grundlagen|kochbuch", name, re.IGNORECASE):
            continue
        zut, gesehen = [], set()
        for z in zeilen:
            for x in zutat(z):
                k = re.sub(r"[^a-zäöüß]", "", x.lower())
                if k and k not in gesehen:
                    gesehen.add(k)
                    zut.append(x)
        if len(zut) < 2:
            continue
        merk = ""
        if not any(FLEISCH.search(x) for x in zut) and not FLEISCH.search(name):
            merk += "V"
        mi = minuten(text)
        if mi is not None and mi <= 30:
            merk += "S"
        if KEINE_IDEE.search(name) or len(zut) < 4:
            merk += "X"
        rezepte.append({"n": name, "z": ", ".join(zut[:16]), "m": merk})
    rezepte.sort(key=lambda r: r["n"].lower())
    daten = {
        "quelle": "Wikibooks-Kochbuch, https://de.wikibooks.org/wiki/Kochbuch",
        "lizenz": "CC BY-SA 4.0, https://creativecommons.org/licenses/by-sa/4.0/deed.de",
        "hinweis": "Zutaten für die Einkaufsliste vereinfacht. Autoren: siehe Versionsgeschichte der jeweiligen Seite.",
        "stand": datetime.date.today().isoformat(),
        "rezepte": rezepte,
    }
    import os
    os.makedirs(os.path.dirname(ziel) or ".", exist_ok=True)
    with open(ziel, "w", encoding="utf-8") as f:
        json.dump(daten, f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")
    veg = sum("V" in r["m"] for r in rezepte)
    ideen = sum("X" not in r["m"] for r in rezepte)
    print(f"{len(rezepte)} Rezepte geschrieben ({ideen} als Idee, {veg} vegetarisch)")
    for r in rezepte[:: max(1, len(rezepte) // 25)]:
        print(" ", r["n"], "|", r["m"], "|", r["z"])


if __name__ == "__main__":
    main(sys.argv[1])
