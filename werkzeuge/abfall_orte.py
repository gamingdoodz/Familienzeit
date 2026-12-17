#!/usr/bin/env python3
"""
Verzeichnis der Orte, für die FamilienZeit den Müllkalender automatisch findet.

Welche Abfallbetriebe welches System nutzen, steht im freien Projekt
github.com/mampfes/hacs_waste_collection_schedule (MIT-Lizenz, Steffen Zimmermann und Mitwirkende).
Dieses Skript liest dort nur die Listen der Betriebe aus (AWIDO, AbfallNavi, Jumomind/MyMuell)
und fragt dann bei jedem Betrieb die Orte ab. Ergebnis: eine kleine JSON-Datei, die der App beiliegt.
Die Abfuhrtermine selbst holt später das Handy direkt beim Betrieb.

Aufruf: abfall_orte.py <pfad zu hacs_waste_collection_schedule> <ausgabe.json> [Prüf-Ort ...]
"""
import ast
import concurrent.futures as cf
import datetime
import json
import sys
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


def main():
    wcs, ausgabe, *pruefen = sys.argv[1:]
    awido = liste_aus(f"{wcs}/{QUELLE}/source/awido_de.py", "SERVICE_MAP")
    navi = liste_aus(f"{wcs}/{QUELLE}/service/AbfallnaviDe.py", "SERVICE_DOMAINS")
    jumo = liste_aus(f"{wcs}/{QUELLE}/source/jumomind_de.py", "SERVICE_MAP")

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

    def abfragen(a):
        system, kennung, name, adresse = a
        try:
            if system == "awido":
                return a, None, awido_orte(kennung)
            if system == "navi":
                basis, orte = navi_orte(kennung)
                return a, basis, orte
            return a, None, jumo_orte(kennung)
        except Exception as e:  # noqa: BLE001
            print(f"  übersprungen {system}:{kennung} ({name}): {e}", file=sys.stderr)
            return a, None, []

    anbieter, orte = [], []
    with cf.ThreadPoolExecutor(8) as pool:
        for (system, kennung, name, adresse), basis, gefunden in pool.map(abfragen, auftraege):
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

    orte.sort(key=lambda o: (o[0].lower(), o[1]))
    daten = {
        "stand": datetime.date.today().isoformat(),
        "quelle": "Betriebe laut github.com/mampfes/hacs_waste_collection_schedule (MIT)",
        "anbieter": anbieter,
        "orte": orte,
    }
    with open(ausgabe, "w", encoding="utf-8") as f:
        json.dump(daten, f, ensure_ascii=False, separators=(",", ":"))
    print(f"{len(anbieter)} Betriebe, {len(orte)} Orte", file=sys.stderr)

    for wort in pruefen:
        print(f"\n== Prüfung {wort}", file=sys.stderr)
        for o in orte:
            if wort.lower() in o[0].lower():
                a = anbieter[o[1]]
                print(f"  {o[0]} -> {a['s']}:{a['k']} ({a['n']}) key={o[2]}", file=sys.stderr)
                if a["s"] == "awido":
                    strassen = holen(f"https://awido.cubefour.de/WebServices/Awido.Service.svc/secure/getGroupedStreets/{o[2]}",
                                     {"client": a["k"]})
                    print(f"    {len(strassen)} Straßen, z. B. {[s['value'] for s in strassen[:5]]}", file=sys.stderr)
                    if strassen:
                        d = holen(f"https://awido.cubefour.de/WebServices/Awido.Service.svc/secure/getData/{strassen[0]['key']}",
                                  {"fractions": "", "client": a["k"]})
                        print(f"    Fraktionen: {[(f['snm'], f['nm'], f.get('clr'), f.get('icon')) for f in d['fracts']]}", file=sys.stderr)
                        print(f"    Termine: {[(c['dt'], c['fr']) for c in d['calendar'] if c.get('ad') is not None][:8]}", file=sys.stderr)
                        print(f"    Beispiel roh: {json.dumps(d['calendar'][:2], ensure_ascii=False)[:600]}", file=sys.stderr)


if __name__ == "__main__":
    main()
