#!/usr/bin/env python3
"""
Holt die Rezepte aus dem Wikibooks-Kochbuch (de.wikibooks.org, Lizenz CC BY-SA 4.0) und schreibt sie
kompakt für die App nach app/src/main/resources/rezepte.json:

  {"quelle": ..., "lizenz": ..., "stand": "2026-12-18", "rezepte": [{"n": Name, "z": "Zutat, 500 g Zutat, …", "m": "V"}]}

Nur Rezepte mit Zutaten-Abschnitt. Zutaten werden für die Einkaufsliste vereinfacht: Wiki-Formatierung,
Klammern und Zusätze („fein gehackt“) weg, Mengen nur in g/kg/ml/l oder Stück. „m“ enthält V, wenn keine
Zutat nach Fleisch oder Fisch klingt (vegetarisch), S bei höchstens 30 Minuten Zubereitungszeit, wenn angegeben.

Aufruf: python3 werkzeuge/rezepte.py ZIELDATEI
"""
import datetime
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
EINHEIT_BEHALTEN = re.compile(r"^(\d+(?:[.,]\d+)?)\s*(g|kg|ml|l|Liter|Stück|Stk\.?)?\.?\s+(.+)$", re.IGNORECASE)
EINHEIT_WEG = re.compile(
    r"^(?:ca\.?\s*|etwa\s*)?[\d½¼¾⅓⅔/.,\-– ]*\s*(?:EL|TL|Esslöffel|Teelöffel|Prise[n]?|Msp\.?|Messerspitze|Becher|Dose[n]?|"
    r"Pck\.?|Päckchen|Packung(?:en)?|Bund|Tasse[n]?|Glas|Gläser|Zehe[n]?|Scheibe[n]?|Stange[n]?|Zweig[e]?|Blatt|Blätter|"
    r"Suppenlöffel|Fläschchen|Stengel|Stängel|Handvoll|Spritzer|Schuss|Würfel|Tropfen|cl|dl|cm|mm|Kopf|Köpfe|Knolle[n]?|Stiel[e]?|Tüte[n]?|Beutel)?\.?\s+",
    re.IGNORECASE,
)
WEGWOERTER = re.compile(r"^(?:etwas|evtl\.?|eventuell|nach belieben|nach geschmack|einige|wenig|reichlich|frisch(?:e|er|es)?|"
                        r"gemahlen(?:e|er|es)?|klein(?:e|er|es)?|groß(?:e|er|es)?|mittelgroß(?:e|er|es)?|ein(?:e|en|er)?|n\.\s*b\.)\s+",
                        re.IGNORECASE)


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
    t = re.sub(r"<ref[^>]*/>|<ref.*?</ref>", "", t, flags=re.S)
    t = re.sub(r"<[^>]+>", "", t)
    t = re.sub(r"\{\{[^{}]*\}\}", "", t)
    t = re.sub(r"\[\[(?:[^\]|]*\|)?([^\]]*)\]\]", r"\1", t)
    t = re.sub(r"\[https?://\S+\s*([^\]]*)\]", r"\1", t)
    t = t.replace("'''", "").replace("''", "")
    t = t.replace("Kochbuch/", "")
    return t


def zutat(zeile):
    t = wiki_rein(zeile).strip(" *#:;-–•\t")
    t = re.sub(r"\([^)]*\)", "", t)          # Klammern weg
    t = re.split(r",|;| oder | zum | für | zur | als | nach Belieben", t)[0]
    t = re.sub(r"\s+", " ", t).strip(" .:")
    t = re.sub(r"^(?:Gewürze|Optional|Wahlweise|Zum Beispiel|z\.\s*B\.)\s*:?\s*", "", t, flags=re.IGNORECASE)
    t = re.sub(r"^(?:Liter|L|Prise|Msp\.?)\s+", "", t)
    if not t or len(t) > 45:
        return []
    menge = ""
    weg = EINHEIT_WEG.match(t)
    m = None if (weg and re.search(r"[A-Za-zäöü]", weg.group(0))) else EINHEIT_BEHALTEN.match(t)
    if m:
        einheit = (m.group(2) or "").lower()
        if einheit in ("liter",):
            einheit = "l"
        if einheit.startswith("st"):
            einheit = ""
        menge = (m.group(1) + (" " + einheit if einheit else "")).strip()
        t = m.group(3)
    else:
        t = EINHEIT_WEG.sub("", t, count=1)
    for _ in range(3):
        t = WEGWOERTER.sub("", t)
    t = t.strip(" .:")
    if not t or not t[0].isalpha() or WEG_ZUTATEN.match(t):
        return []
    teile = [x.strip() for x in re.split(r"\s+und\s+|\s*&\s*|\s+/\s+", t) if x.strip()] if len(t.split()) <= 4 else [t]
    out = []
    for i, x in enumerate(teile):
        x = x[0].upper() + x[1:]
        out.append(((menge + " ") if (menge and i == 0) else "") + x)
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
