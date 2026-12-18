#!/usr/bin/env python3
"""
Verzeichnis der Orte, für die FamilienZeit den Müllkalender automatisch findet.

Welche Abfallbetriebe welches System nutzen, steht im freien Projekt
github.com/mampfes/hacs_waste_collection_schedule (MIT-Lizenz, Steffen Zimmermann und Mitwirkende).
Dieses Skript liest dort nur die Listen der Betriebe aus (AWIDO, AbfallNavi, Jumomind/MyMuell, Abfall+/abfall.io)
und fragt dann bei jedem Betrieb die Orte ab. Ergebnis: eine kleine JSON-Datei, die der App beiliegt.
Die Abfuhrtermine selbst holt später das Handy direkt beim Betrieb.

Aufruf: abfall_orte.py <pfad zu hacs_waste_collection_schedule> <ausgabe.json> [Prüf-Ort ...]
"""
import ast
import concurrent.futures as cf
import datetime
import html
import json
import re
import sys
import urllib.error
import urllib.parse
import urllib.request

QUELLE = "custom_components/waste_collection_schedule/waste_collection_schedule"
UA = {"User-Agent": "FamilienZeit-Verzeichnis", "Accept-Encoding": "identity"}


def liste_aus(datei, name):
    baum = ast.parse(open(datei, encoding="utf-8").read())
    for knoten in baum.body:
        if isinstance(knoten, ast.Assign) and any(getattr(z, "id", None) == name for z in knoten.targets):
            return ast.literal_eval(knoten.value)
    raise SystemExit(f"{name} nicht in {datei}")


def holen(url, params=None):
    if params:
        url += ("&" if "?" in url else "?") + urllib.parse.urlencode(params, doseq=True)
    with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=40) as a:
        return json.loads(a.read().decode("utf-8"))


def awido_orte(kunde):
    orte = holen(f"https://awido.cubefour.de/WebServices/Awido.Service.svc/secure/getPlaces/client={kunde}")
    return [(o["value"].strip(), str(o["key"])) for o in orte if o.get("value", "").strip()]


def navi_basis(dienst):
    if dienst in ("unna", "frankenthal", "awvlippe", "kranenburg"):
        return [f"https://abfallapp.regioit.de/abfall-app-{dienst}/rest",
                f"https://{dienst}-abfallapp.regioit.de/abfall-app-{dienst}/rest"]
    return [f"https://{dienst}-abfallapp.regioit.de/abfall-app-{dienst}/rest",
            f"https://abfallapp.regioit.de/abfall-app-{dienst}/rest"]


def navi_orte(dienst):
    fehler = None
    for basis in navi_basis(dienst):
        try:
            return basis, [(o["name"].strip(), str(o["id"])) for o in holen(basis + "/orte")]
        except Exception as e:  # noqa: BLE001
            fehler = e
    raise fehler


def jumo_orte(dienst):
    orte = holen(f"https://{dienst}.jumomind.com/mmapp/api.php", {"r": "cities_web"})
    return [(o["name"].strip(), f'{o["id"]}|{o.get("area_id") or ""}|{1 if o.get("has_streets", True) else 0}')
            for o in orte if o.get("name", "").strip()]


STAEDTE = [
    ("berlin", "Berliner Stadtreinigung (BSR)", "Berlin"),
    ("koeln", "AWB Köln", "Köln"),
    ("leipzig", "Stadtreinigung Leipzig", "Leipzig"),
    ("stuttgart", "Abfallwirtschaft Stuttgart", "Stuttgart"),
]

AIO = "https://api.abfall.io/"
AIO_MODUS = "d6c5855a62cf32a4dadbc2831f0f295f"
GQL = "https://widgets.abfall.io/graphql"


def senden(url, daten, kopf=None):
    h = dict(UA)
    h.update(kopf or {})
    with urllib.request.urlopen(urllib.request.Request(url, data=daten, headers=h), timeout=40) as a:
        return a.read().decode("utf-8", "replace")


def aio_orte(kennung, titel):
    """Abfall+ (alt): erste Auswahl des Formulars = Orte (Kommune oder Bezirk). Schlüssel „feld=wert“."""
    t = senden(AIO + "?" + urllib.parse.urlencode({"key": kennung, "modus": AIO_MODUS, "waction": "init"}), b"")
    m = re.search(r'<select[^>]*name="([^"]+)"[^>]*>(.*?)</select>', t, re.S)
    if not m:
        return []
    feld = m.group(1)
    werte = [(html.unescape(n).strip(), v) for v, n in re.findall(r'<option[^>]*value="([^"]*)"[^>]*>([^<]*)', m.group(2))]
    werte = [(n, v) for n, v in werte if v not in ("", "0") and n]
    if feld == "f_id_strasse":
        # Gleich Straßen: der Betrieb ist eine Stadt. Ortsname aus dem Titel.
        name = re.sub(r"^(Stadt|Gemeinde|Landkreis|Kreisstadt)\s+", "", titel.split("(")[0]).strip()
        return [(name, "")]
    return [(n, f"{feld}={v}") for n, v in werte]


def aio3_orte(kennung, adresse):
    """Abfall+ (neu, GraphQL): Städte, bei Ortsteilen die Ortsteile. Schlüssel „c:id|HN“ oder „d:id|HN“."""
    cfg = json.loads(senden(AIO + "?" + urllib.parse.urlencode({"key": kennung}), None))
    kopf = {"Content-Type": "application/json", "x-abfallplus-api-key": cfg["apiKey"]}
    if adresse:
        kopf["Origin"] = adresse.rstrip("/")
        kopf["Referer"] = adresse.rstrip("/") + "/"

    def gql(q, v=None):
        return json.loads(senden(GQL, json.dumps({"query": q, "variables": v or {}}).encode(), kopf))["data"]

    staedte = gql("query { cities { id name idHouseNumber districtsCount appointmentsSupported } }")["cities"]
    orte = []
    for c in staedte:
        if c.get("appointmentsSupported") is False:
            continue
        name = c["name"].strip()
        if (c.get("districtsCount") or 0) > 1:
            teile = gql("query D($id:ID!){ city(id:$id){ districts { id name idHouseNumber } } }", {"id": c["id"]})["city"]["districts"]
            orte.append((name, f"c:{c['id']}|{c.get('idHouseNumber') or ''}"))
            for d in teile:
                n = d["name"].strip()
                if n and n != name and "rename" not in n.lower():
                    orte.append((f"{name} ({n})", f"d:{d['id']}|{d.get('idHouseNumber') or ''}"))
        else:
            orte.append((name, f"c:{c['id']}|{c.get('idHouseNumber') or ''}"))
    return orte


def aio_schluessel_aus_ics(wcs, bekannt):
    """Weitere Abfall+-Schlüssel aus den Kalender-Link-Beispielen (doc/ics/yaml) sammeln."""
    import glob
    gefunden = []
    for datei in sorted(glob.glob(f"{wcs}/doc/ics/yaml/*.yaml")):
        text = open(datei, encoding="utf-8").read()
        titel = (re.search(r"^title:\s*(.+)$", text, re.M) or [None, ""])[1].strip()
        for m in re.finditer(r"^\s{2}([^\n:]+):\s*\n\s+url:\s*https://api\.abfall\.io/?\?key=([0-9a-f]{32})", text, re.M):
            name, k = m.group(1).strip(), m.group(2)
            if k in bekannt:
                continue
            bekannt.add(k)
            gefunden.append({"service_id": k, "title": name if "abfall" in titel.lower() and "io" in titel.lower() else titel, "url": ""})
    return gefunden


ORTSTEILE_URL = "https://raw.githubusercontent.com/openpotato/openplzapi.data/main/src/de/osm/streets.csv"


def normal(t):
    t = t.lower().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
    import unicodedata
    t = "".join(z for z in unicodedata.normalize("NFD", t) if not unicodedata.combining(z))
    return re.sub(r"[^a-z0-9]+", " ", t).strip()


OVERPASS = "https://overpass-api.de/api/interpreter"
ORTSARTEN = "^(village|hamlet|suburb|quarter|isolated_dwelling|neighbourhood|town|locality)$"


def overpass(q, versuche=4):
    """Overpass-Abfrage (CSV) mit Wiederholung bei Überlastung."""
    import time
    letzter = None
    for versuch in range(versuche):
        try:
            daten = urllib.parse.urlencode({"data": q}).encode()
            with urllib.request.urlopen(urllib.request.Request(OVERPASS, data=daten, headers=UA), timeout=400) as a:
                text = a.read().decode("utf-8")
            if "runtime error" in text[:2000].lower() or "<html" in text[:200].lower():
                raise RuntimeError(text[:200])
            return text
        except Exception as e:  # noqa: BLE001
            letzter = e
            time.sleep(20 * (versuch + 1))
    raise RuntimeError(f"Overpass: {letzter}")


def osm_kreise():
    """Alle Landkreise und kreisfreien Städte (admin_level 6) sowie Berlin und Hamburg: Relations-ids."""
    text = overpass("""[out:csv(::id, name; false)][timeout:300];
area["ISO3166-1"="DE"]["admin_level"="2"]->.de;
(rel(area.de)["boundary"="administrative"]["admin_level"="6"];
 rel(area.de)["boundary"="administrative"]["admin_level"="4"]["ISO3166-2"~"^DE-(BE|HH)$"];);
out;""")
    kreise = []
    for zeile in text.splitlines():
        t = zeile.split("\t")
        if len(t) >= 2 and t[0].isdigit():
            kreise.append((int(t[0]), t[1]))
    if len(kreise) < 350:
        raise RuntimeError(f"nur {len(kreise)} Kreise")
    return kreise


def osm_doerfer(kreis):
    """
    Dörfer und Ortsteile eines Kreises aus OpenStreetMap: [(name, gemeinde, ags)].
    Je Gemeinde (admin_level 8) alle Orte darin; ohne Gemeinden (kreisfreie Stadt, Berlin) zählt der Kreis als Gemeinde.
    """
    rid, kname = kreis
    kopf = '[out:csv(::type, name, "de:amtlicher_gemeindeschluessel"; false)][timeout:300];'
    q = kopf + f"""
area({3600000000 + rid})->.k;
rel(area.k)["boundary"="administrative"]["admin_level"="8"]["de:amtlicher_gemeindeschluessel"];
map_to_area->.gem;
foreach.gem->.g(
  .g out;
  node(area.g)[place~"{ORTSARTEN}"][name];
  out;
);"""
    text = overpass(q)
    if "area\t" not in text:
        text = overpass(kopf + f"""
area({3600000000 + rid})->.k;
.k out;
node(area.k)[place~"{ORTSARTEN}"][name];
out;""")
    ergebnis, gemeinde, ags = [], None, None
    for zeile in text.splitlines():
        t = zeile.split("\t")
        if len(t) < 2:
            continue
        if t[0] == "area":
            gemeinde, ags = t[1], (t[2] if len(t) > 2 else "")[:8]
        elif t[0] == "node" and gemeinde and t[1].strip():
            ergebnis.append((t[1].strip(), gemeinde, ags))
    return ergebnis


def plz_ortsteile(quelle=ORTSTEILE_URL):
    """Ortsteile aus openpotato/openplzapi.data (Straßen mit Gemeinde, Stadtteil, Gemeindeschlüssel)."""
    import csv
    import io
    if quelle.startswith("http"):
        with urllib.request.urlopen(urllib.request.Request(quelle, headers=UA), timeout=300) as a:
            text = a.read().decode("utf-8")
    else:
        text = open(quelle, encoding="utf-8").read()
    paare = set()
    for z in csv.DictReader(io.StringIO(text)):
        ort = z["Locality"].strip()
        if not ort:
            continue
        ags = z["RegionalKey"][:8]
        paare.add(("", ort, ags))  # Gemeinde selbst (für die Zuordnung zum Landkreis)
        for teil in (z.get("Borough") or "", z.get("Suburb") or ""):
            if teil.strip():
                paare.add((teil.strip(), ort, ags))
    return paare


UNWICHTIG = re.compile(r"\b(bezirk|stadtbezirk|innenstadt|stadtmitte|zentrum|kernstadt|nord|sued|ost|west|mitte|gewerbegebiet|industriegebiet|siedlung)\b")


def ortsteile(orte, anbieter, quellen):
    """
    Ortsteile und Dörfer, die nicht selbst im Verzeichnis stehen („Unterrombach“ gehört zu Aalen), als [name, index in orte].
    [quellen]: Menge von (ortsteil, gemeinde, gemeindeschlüssel); ortsteil leer = nur die Gemeinde.
    Gleich heißende Gemeinden werden über den Landkreis (erste 5 Stellen des Schlüssels) dem richtigen Betrieb zugeordnet:
    ein Betrieb gilt für die Landkreise seiner eindeutig zuzuordnenden Orte.
    """
    ags_von = {}
    for _, g, ags in quellen:
        if ags:
            ags_von.setdefault(normal(g), set()).add(ags)
    namen = {}
    for i, o in enumerate(orte):
        namen.setdefault(normal(o[0]), []).append(i)
    schon_da = set(namen)
    for o in orte:
        if "(" in o[0]:
            schon_da.add(normal(o[0].split("(")[1]))
    # Landkreise je Betrieb
    kreise = {}
    for name, idx in namen.items():
        a = ags_von.get(name)
        if a and len(a) == 1:
            for i in idx:
                kreise.setdefault(orte[i][1], set()).add(next(iter(a))[:5])
    teile = set()
    for teil, g, ags in quellen:
        nt, ng = normal(teil), normal(g)
        if not nt or len(nt) < 3 or nt == ng or nt in schon_da or any(c.isdigit() for c in nt) or UNWICHTIG.search(nt):
            continue
        for i in namen.get(ng, []):
            k = kreise.get(orte[i][1], set())
            passt = (ags[:5] in k) if (k and ags) else len(ags_von.get(ng, ())) == 1
            if passt:
                teile.add((teil, i))
    # Gleicher Ortsteil-Name in derselben Gemeinde nur einmal (Schreibweisen)
    gesehen, ergebnis = set(), []
    for t, i in sorted(teile, key=lambda e: (e[0].lower(), e[1])):
        if (normal(t), i) not in gesehen:
            gesehen.add((normal(t), i))
            ergebnis.append([t, i])
    return ergebnis


def alle_ortsteil_quellen():
    """Ortsteile aus openplz und OpenStreetMap. [fehlt] ist wahr, wenn Teile ausfielen (dann alte behalten)."""
    import os
    if os.environ.get("FZ_OHNE_OSM"):
        # Schneller Lauf (Push auf einen Zweig): Ortsteile vom letzten Mal behalten
        print("  Ortsteile diesmal nicht neu geladen", file=sys.stderr)
        return set(), True
    quellen = set()
    fehlt = False
    try:
        quellen |= plz_ortsteile()
    except Exception as e:  # noqa: BLE001
        print(f"  openplz nicht geladen: {e}", file=sys.stderr)
        fehlt = True
    try:
        kreise = osm_kreise()
    except Exception as e:  # noqa: BLE001
        print(f"  OSM-Kreise nicht geladen: {e}", file=sys.stderr)
        return quellen, True
    ohne = []
    # Zwei gleichzeitig (so viel erlaubt Overpass je Adresse), jeder Kreis eine kleine Abfrage
    with cf.ThreadPoolExecutor(2) as pool:
        for k, l in zip(kreise, pool.map(lambda x: _sicher(osm_doerfer, x), kreise)):
            if l is None:
                ohne.append(k[1])
                continue
            quellen |= set(l)
            quellen |= {("", g, a) for _, g, a in l}
    print(f"  OSM: {len(kreise) - len(ohne)} von {len(kreise)} Kreisen, {len(quellen)} Einträge", file=sys.stderr)
    if ohne:
        print(f"  OSM ohne Antwort: {ohne[:30]}", file=sys.stderr)
    return quellen, fehlt or bool(ohne)


def _sicher(f, x):
    try:
        return f(x)
    except Exception as e:  # noqa: BLE001
        print(f"  {e}", file=sys.stderr)
        return None


def main():
    wcs, ausgabe, *pruefen = sys.argv[1:]
    awido = liste_aus(f"{wcs}/{QUELLE}/source/awido_de.py", "SERVICE_MAP")
    navi = liste_aus(f"{wcs}/{QUELLE}/service/AbfallnaviDe.py", "SERVICE_DOMAINS")
    jumo = liste_aus(f"{wcs}/{QUELLE}/source/jumomind_de.py", "SERVICE_MAP")
    aio = liste_aus(f"{wcs}/{QUELLE}/service/AbfallIO.py", "SERVICE_MAP")
    aio3 = liste_aus(f"{wcs}/{QUELLE}/service/AbfallIOGraphQL.py", "SERVICE_MAP")
    aio3 += aio_schluessel_aus_ics(wcs, {s["service_id"] for s in aio + aio3})

    auftraege = []  # (system, kennung, name, adresse)
    gesehen = set()
    for s in awido:
        if ("awido", s["service_id"]) not in gesehen:
            gesehen.add(("awido", s["service_id"]))
            auftraege.append(("awido", s["service_id"], s["title"], s.get("url", "")))
    for s in navi:
        if ("navi", s["service_id"]) not in gesehen:
            gesehen.add(("navi", s["service_id"]))
            auftraege.append(("navi", s["service_id"], s["title"], s.get("url", "")))
    for kennung, s in jumo.items():
        auftraege.append(("jumo", kennung, (s.get("list") or [kennung])[0] if len(s.get("list") or []) == 1
                          else s.get("comment") or kennung, s.get("url", "")))

    for s in aio3 + aio:
        # Gleicher Schlüssel in beiden Listen: erst neu versuchen, sonst alt (siehe abfragen)
        if ("aio", s["service_id"]) not in gesehen and s.get("country", "de") == "de":
            gesehen.add(("aio", s["service_id"]))
            auftraege.append(("aio", s["service_id"], s["title"], s.get("url", "")))

    def abfragen(a):
        system, kennung, name, adresse = a
        try:
            if system == "awido":
                return a, None, awido_orte(kennung)
            if system == "navi":
                basis, orte = navi_orte(kennung)
                return a, basis, orte
            if system == "aio":
                # Neue Schnittstelle (GraphQL) bevorzugt, sonst das alte Formular. Bei Aussetzern bis zu 3 Versuche.
                for versuch in range(3):
                    try:
                        orte = aio3_orte(kennung, adresse)
                        if orte:
                            return ("aio3", kennung, name, adresse), adresse.rstrip("/"), orte
                        break
                    except urllib.error.HTTPError as e:
                        if e.code in (401, 403, 404):
                            break
                    except ValueError:
                        break  # keine JSON-Antwort: altes Formular
                    except Exception as e:  # noqa: BLE001
                        print(f"  aio3 {kennung} Versuch {versuch + 1}: {e}", file=sys.stderr)
                return a, None, aio_orte(kennung, name)
            return a, None, jumo_orte(kennung)
        except Exception as e:  # noqa: BLE001
            print(f"  übersprungen {system}:{kennung} ({name}): {e}", file=sys.stderr)
            return a, None, []

    # Altes Verzeichnis: fällt ein Betrieb diesmal aus, bleiben seine Orte vom letzten Mal
    try:
        vorher = json.load(open(ausgabe, encoding="utf-8"))
    except (OSError, ValueError):
        vorher = {"anbieter": [], "orte": []}
    alte_orte = {}
    for o in vorher.get("orte", []):
        b = vorher["anbieter"][o[1]]
        alte_orte.setdefault((b["k"],), (b, []))[1].append((o[0], o[2]))

    anbieter, orte = [], []
    with cf.ThreadPoolExecutor(12) as pool:
        for (system, kennung, name, adresse), basis, gefunden in pool.map(abfragen, auftraege):
            if not gefunden and (kennung,) in alte_orte:
                b, gefunden = alte_orte[(kennung,)]
                system, basis = b["s"], b.get("b")
                print(f"  {system}:{kennung} ({name}): diesmal keine Antwort, Orte vom letzten Mal behalten", file=sys.stderr)
            if not gefunden:
                continue
            nr = len(anbieter)
            eintrag = {"s": system, "k": kennung, "n": name}
            if basis:
                eintrag["b"] = basis
            anbieter.append(eintrag)
            for ortname, schluessel in gefunden:
                orte.append([ortname, nr, schluessel])
            print(f"{system}:{kennung} {name}: {len(gefunden)} Orte", file=sys.stderr)

    # Großstädte mit eigener Adresssuche (in der App fest eingebaut, siehe Muellquellen.strassenSuchen)
    for kennung, name, ortname in STAEDTE:
        orte.append([ortname, len(anbieter), ""])
        anbieter.append({"s": "stadt", "k": kennung, "n": name})

    orte.sort(key=lambda o: (o[0].lower(), o[1]))
    # Ortsteile: neu aus OpenStreetMap; was diesmal nicht kam (Bundesland ohne Antwort), vom letzten Mal behalten
    quellen, fehlt = alle_ortsteil_quellen()
    teile = ortsteile(orte, anbieter, quellen)
    neu = {(o[0], anbieter[o[1]]["k"], o[2]): i for i, o in enumerate(orte)}
    da = {(normal(t), i) for t, i in teile}
    if fehlt or not quellen:
        for t, i in vorher.get("teile", []):
            o = vorher["orte"][i]
            j = neu.get((o[0], vorher["anbieter"][o[1]]["k"], o[2]))
            if j is not None and (normal(t), j) not in da:
                teile.append([t, j])
                da.add((normal(t), j))
        teile.sort(key=lambda e: (e[0].lower(), e[1]))
    print(f"{len(teile)} Ortsteile", file=sys.stderr)
    daten = {
        "stand": datetime.date.today().isoformat(),
        "quelle": "Betriebe laut github.com/mampfes/hacs_waste_collection_schedule (MIT); "
                  "Ortsteile aus OpenStreetMap über openpotato/openplzapi.data (© OpenStreetMap-Mitwirkende, ODbL)",
        "anbieter": anbieter,
        "orte": orte,
        "teile": teile,
    }
    # Nur das Datum neu? Dann alte Datei lassen (sonst gäbe es jeden Tag eine Änderung)
    try:
        alt = json.load(open(ausgabe, encoding="utf-8"))
        if alt.get("anbieter") == anbieter and alt.get("orte") == orte and alt.get("teile") == teile:
            daten["stand"] = alt.get("stand", daten["stand"])
    except (OSError, ValueError):
        pass
    with open(ausgabe, "w", encoding="utf-8") as f:
        json.dump(daten, f, ensure_ascii=False, separators=(",", ":"))
    print(f"{len(anbieter)} Betriebe, {len(orte)} Orte", file=sys.stderr)

    proben(anbieter, orte)
    for wort in pruefen:
        print(f"\n== Prüfung {wort}", file=sys.stderr)
        for t, i in teile:
            if wort.lower() in t.lower():
                print(f"  Ortsteil {t} -> {orte[i][0]} ({anbieter[orte[i][1]]['n']})", file=sys.stderr)
        for o in orte:
            if wort.lower() in o[0].lower():
                a = anbieter[o[1]]
                print(f"  {o[0]} -> {a['s']}:{a['k']} ({a['n']}) key={o[2]}", file=sys.stderr)
                if a["s"] == "awido":
                    strassen = holen(f"https://awido.cubefour.de/WebServices/Awido.Service.svc/secure/getGroupedStreets/{o[2]}",
                                     {"client": a["k"]})
                    if strassen:
                        zus = holen(f"https://awido.cubefour.de/WebServices/Awido.Service.svc/secure/getStreetAddons/{strassen[0]['key']}",
                                    {"client": a["k"]})
                        print(f"    Hausnummern {strassen[0]['value']}: {json.dumps(zus, ensure_ascii=False)[:300]}", file=sys.stderr)
                    print(f"    {len(strassen)} Straßen, z. B. {[s['value'] for s in strassen[:5]]}", file=sys.stderr)
                    if strassen:
                        d = holen(f"https://awido.cubefour.de/WebServices/Awido.Service.svc/secure/getData/{strassen[0]['key']}",
                                  {"fractions": "", "client": a["k"]})
                        print(f"    Fraktionen: {[(f['snm'], f['nm'], f.get('clr'), f.get('icon')) for f in d['fracts']]}", file=sys.stderr)
                        print(f"    Termine: {[(c['dt'], c['fr']) for c in d['calendar'] if c.get('ad') is not None][:8]}", file=sys.stderr)
                        print(f"    Beispiel roh: {json.dumps(d['calendar'][:2], ensure_ascii=False)[:600]}", file=sys.stderr)


def proben(anbieter, orte):
    """Rohe Antworten je System zeigen (zum Prüfen der App-Auswertung)."""
    def zeig(titel, wert):
        print(f"    {titel}: {json.dumps(wert, ensure_ascii=False)[:700]}", file=sys.stderr)
    for system, ort in (("navi", "Kummerfeld"), ("navi", "Aachen"), ("jumo", "Celle"), ("jumo", "Darmstadt")):
        o = next((o for o in orte if anbieter[o[1]]["s"] == system and o[0] == ort), None)
        if not o:
            continue
        a = anbieter[o[1]]
        print(f"\n== Probe {system} {ort} ({a['k']}) key={o[2]}", file=sys.stderr)
        try:
            if system == "navi":
                b = a["b"]
                st = holen(f"{b}/orte/{o[2]}/strassen")
                zeig("strassen", st[:3])
                hn = holen(f"{b}/strassen/{st[0]['id']}")
                zeig("strasse", hn)
                fr = holen(f"{b}/fraktionen")
                zeig("fraktionen", fr)
                ziel = f"hausnummern/{hn['hausNrList'][0]['id']}" if hn.get("hausNrList") else f"strassen/{st[0]['id']}"
                zeig("termine", holen(f"{b}/{ziel}/termine", [("fraktion", f["id"]) for f in fr])[:4])
            else:
                url = f"https://{a['k']}.jumomind.com/mmapp/api.php"
                cid, area, hat = o[2].split("|")
                if hat == "1":
                    st = holen(url, {"r": "streets", "city_id": cid})
                    zeig("streets", st[:3])
                    area = st[0]["area_id"]
                zeig("trash", holen(url, {"r": "trash", "city_id": cid, "area_id": area}))
                zeig("dates", holen(url, {"r": "dates/0", "city_id": cid, "area_id": area, "ws": 3})[:4])
        except Exception as e:  # noqa: BLE001
            print(f"    Fehler: {e}", file=sys.stderr)


if __name__ == "__main__":
    main()
