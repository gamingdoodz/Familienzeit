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
    # abfall.io-Schlüssel aus mampfes, die noch fehlen
    for k in sys.argv[1:]:
        zeig(f"aio {k}", f"https://api.abfall.io/?key={k}", n=150)

    print("\n=== abfall-app.net")
    js_endpunkte("https://soest.abfall-app.net/", "https://soest.abfall-app.net/")
    for p in ("api/streets", "api/v1/streets", "streets", "search?q=Haupt", "api/search?q=Haupt", "districts"):
        zeig(p, "https://soest.abfall-app.net/" + p, n=300)

    print("\n=== C-Trace Bremen")
    st, t = req("https://web.c-trace.de/bremenabfallkalender/Abfallkalender")
    print("  ", st, re.sub(r"\s+", " ", t)[:1500])
    for m in re.findall(r'(?:src|href|action)="([^"]+)"', t)[:40]:
        print("   link:", m)

    print("\n=== Köln")
    zeig("streets", "https://www.awbkoeln.de/api/streets?street_name=Aachener&form=json")
    zeig("streets2", "https://www.awbkoeln.de/api/streets?street_name=Aachener%20Str&building_number=1&form=json")
    zeig("calendar", "https://www.awbkoeln.de/api/calendar?street_code=2&building_number=50&start_year=2026&start_month=12&end_year=2027&end_month=12&form=json", n=400)

    print("\n=== Berlin BSR")
    js_endpunkte("https://www.bsr.de/abfuhrkalender-20520.php", "https://www.bsr.de/")
    for u in ("https://umnewforms.bsr.de/p/de.bsr.adressen.app/plzSet/plzSet?searchQuery=Kurf%C3%BCrstendamm::1",
              "https://umnewforms.bsr.de/p/de.bsr.adressen.app/addressSearch?searchQuery=Kurf%C3%BCrstendamm%201",
              "https://umnewforms.bsr.de/p/de.bsr.adressen.app/plzSet?searchQuery=Kurf%C3%BCrstendamm"):
        zeig("bsr", u, n=500)

    print("\n=== Hamburg")
    js_endpunkte("https://www.stadtreinigung.hamburg/abfuhrkalender/", "https://www.stadtreinigung.hamburg/")
    for u in ("https://backend.stadtreinigung.hamburg/kalender/strassen?query=Jungfernstieg",
              "https://backend.stadtreinigung.hamburg/strassen?search=Jungfernstieg",
              "https://backend.stadtreinigung.hamburg/api/strassen?q=Jungfernstieg"):
        zeig("hh", u, n=400)

    print("\n=== Leipzig")
    zeig("streets", "https://stadtreinigung-leipzig.de/rest/odata/Streets?search=Karl-Liebknecht", n=900)

    print("\n=== München")
    js_endpunkte("https://www.awm-muenchen.de/entsorgen/abfuhrkalender", "https://www.awm-muenchen.de/")

    print("\n=== Frankfurt")
    js_endpunkte("https://www.fes-frankfurt.de/services/abfallkalender", "https://www.fes-frankfurt.de/")

    print("\n=== Düsseldorf ohne Chrome")
    zeig("awista", "https://www.awista-kommunal.de/abfallkalender", n=300)


main()
