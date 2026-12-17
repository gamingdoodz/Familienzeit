#!/usr/bin/env python3
"""Vorübergehende Probe: weitere Systeme und Großstädte (Adresssuche finden)."""
import json, re, sys, urllib.parse, urllib.request

UA = {"User-Agent": "Mozilla/5.0 (Linux; Android 14) FamilienZeit", "Accept-Encoding": "identity", "Accept": "*/*"}


def req(url, data=None, headers=None):
    h = dict(UA); h.update(headers or {})
    if isinstance(data, dict):
        data = urllib.parse.urlencode(data, doseq=True).encode()
    try:
        with urllib.request.urlopen(urllib.request.Request(url, data=data, headers=h), timeout=30) as a:
            return a.status, a.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")
    except Exception as e:
        return -1, str(e)


def zeig(titel, url, data=None, headers=None, n=700):
    st, t = req(url, data, headers)
    print(f"-- {titel} [{st}] {url}\n   {re.sub(r'\\s+', ' ', t)[:n]}")
    return t


def js_endpunkte(seite, basis):
    t = zeig("seite", seite, n=300)
    skripte = re.findall(r'<script[^>]+src="([^"]+)"', t)
    print("   skripte:", skripte[:15])
    for s in skripte[:15]:
        u = urllib.parse.urljoin(basis, s)
        st, js = req(u)
        treffer = set(re.findall(r'["\'`](/[A-Za-z0-9_\-/.]*(?:api|rest|ajax|json|search|suche|strasse|street|address|adress)[A-Za-z0-9_\-/.?=&]*)["\'`]', js, re.I))
        treffer |= set(re.findall(r'https?://[A-Za-z0-9.\-]+/[A-Za-z0-9_\-/.]*(?:api|rest|search|strasse|street|address|adress)[A-Za-z0-9_\-/.?=&]*', js, re.I))
        if treffer:
            print("   in", s, "->", sorted(treffer)[:25])
    for m in re.findall(r'(?:action|data-url|data-src|href)="([^"]*(?:api|ajax|search|strasse|street|ical|ics)[^"]*)"', t, re.I)[:25]:
        print("   attr:", m)


def main():
    print("=== Berlin")
    zeig("streets", "https://umnewforms.bsr.de/p/de.bsr.adressen.app/streetNames?searchQuery=Kurf%C3%BCrsten", n=600)
    t = zeig("plz", "https://umnewforms.bsr.de/p/de.bsr.adressen.app/plzSet/plzSet?searchQuery=" + urllib.parse.quote("Kurfürstendamm:::21"), n=600)
    try:
        sid = json.loads(t)[0]["value"]
        f = f"AddrKey eq '{sid}' and DateFrom eq datetime'2026-12-01T00:00:00' and DateTo eq datetime'2027-12-01T00:00:00'"
        zeig("events", "https://umnewforms.bsr.de/p/de.bsr.adressen.app/abfuhrEvents?filter=" + urllib.parse.quote(f), n=900)
    except Exception as e:
        print("fehler", e)
    print("=== Stuttgart")
    zeig("strassen", "https://service.stuttgart.de/lhs-services/aws/strassennamen?street=Haupt", n=500)
    zeig("strassen2", "https://service.stuttgart.de/lhs-services/aws/strassennamen?query=Haupt", n=500)
    print("=== Köln Bahnhofplatz")
    zeig("koeln", "https://www.awbkoeln.de/api/streets?street_name=Bahnhofpl&building_number=1&form=json", n=900)
    print("=== Leipzig ical")
    zeig("lpz", "https://stadtreinigung-leipzig.de/wir-kommen-zu-ihnen/abfallkalender/ical.ics?position_nos=24395,24396,65158,96387&name=Karl-Liebknecht-Stra%C3%9Fe%201&mode=download", n=900)


main()
