#!/usr/bin/env python3
"""Vorübergehende Probe: wie antworten Abfall.IO (alt und v3) für die Betriebe aus mampfes?"""
import ast, json, re, sys, urllib.parse, urllib.request

Q = "custom_components/waste_collection_schedule/waste_collection_schedule"
UA = {"User-Agent": "Mozilla/5.0 (X11; Linux x86_64; rv:145.0) Gecko/20100101 Firefox/145.0", "Accept-Encoding": "identity"}
MODUS = "d6c5855a62cf32a4dadbc2831f0f295f"


def liste(datei, name):
    for k in ast.parse(open(datei, encoding="utf-8").read()).body:
        if isinstance(k, ast.Assign) and any(getattr(z, "id", None) == name for z in k.targets):
            return ast.literal_eval(k.value)


def req(url, data=None, headers=None, methode=None):
    h = dict(UA); h.update(headers or {})
    if isinstance(data, dict):
        data = urllib.parse.urlencode(data, doseq=True).encode()
    r = urllib.request.Request(url, data=data, headers=h, method=methode)
    try:
        with urllib.request.urlopen(r, timeout=40) as a:
            return a.status, a.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")


def gql(api, query, var=None, origin=None):
    h = {"Content-Type": "application/json", "x-abfallplus-api-key": api}
    if origin:
        h["Origin"] = origin; h["Referer"] = origin + "/"
    return req("https://widgets.abfall.io/graphql", json.dumps({"query": query, "variables": var or {}}).encode(), h)


def main():
    wcs = sys.argv[1]
    alt = liste(f"{wcs}/{Q}/service/AbfallIO.py", "SERVICE_MAP")
    neu = liste(f"{wcs}/{Q}/service/AbfallIOGraphQL.py", "SERVICE_MAP")
    for s in alt + neu:
        k = s["service_id"]
        print(f"\n### {s['title']} {k}")
        st, t = req("https://api.abfall.io/?" + urllib.parse.urlencode({"key": k}))
        print(f"  v3-init GET {st}: {t[:200]!r}")
        try:
            cfg = json.loads(t)
            api = cfg["apiKey"]
            print("  PUB_ABFALLTYPEN:", json.dumps(cfg.get("settings", {}).get("PUB_ABFALLTYPEN"), ensure_ascii=False)[:300])
            origin = s.get("url", "").rstrip("/") or None
            for q, v in (("query { cities { id name idHouseNumber districtsCount appointmentsSupported } }", None),
                         ("query C($q:String){ cities(query:$q) { id name idHouseNumber districtsCount appointmentsSupported } }", {"q": ""})):
                st, t = gql(api, q, v, origin)
                print(f"  cities {st}: {t[:400]}")
                try:
                    c = json.loads(t)["data"]["cities"]
                    print(f"  -> {len(c)} Orte")
                    if c:
                        st, t = gql(api, "query D($id:ID!){ city(id:$id){ districts{ id name idHouseNumber } streets { id name idHouseNumber } } }", {"id": c[0]["id"]}, origin)
                        print(f"  city0 {st}: {t[:500]}")
                    break
                except Exception as e:
                    print("  !", e)
        except Exception:
            st, t = req("https://api.abfall.io/?" + urllib.parse.urlencode({"key": k, "modus": MODUS, "waction": "init"}), b"")
            opts = re.findall(r'<option[^>]*value="([^"]*)"[^>]*>([^<]*)', t)
            sel = re.findall(r'<select[^>]*name="([^"]*)"', t)
            hidden = re.findall(r'<input[^>]*type="hidden"[^>]*name="([^"]*)"', t)
            wa = re.findall(r'awk-data-onchange-submit-waction="([^"]+)"', t)
            print(f"  alt-init {st}: selects={sel} hidden={hidden[:6]} waction={wa[:3]} options={len(opts)} {opts[:6]}")
            if not opts:
                print("  roh:", re.sub(r"\s+", " ", t)[:600])
    # Aalen im Detail
    print("\n=== Aalen")
    k = "3ca331fb42d25e25f95014693ebcf855"
    st, t = req("https://api.abfall.io/?" + urllib.parse.urlencode({"key": k, "modus": MODUS, "waction": "init"}), b"")
    print(re.sub(r"\s+", " ", t)[:3000])
    hidden = dict(re.findall(r'<input[^>]*type="hidden"[^>]*name="([^"]*)"[^>]*value="([^"]*)"', t))
    opts = re.findall(r'<option[^>]*value="([^"]*)"[^>]*>([^<]*)', t)
    wa = re.findall(r'awk-data-onchange-submit-waction="([^"]+)"', t)
    aalen = next((v for v, n in opts if "aalen" in n.lower()), None)
    print("Aalen-Option:", aalen, "waction:", wa)
    if aalen and wa:
        args = dict(hidden); args["f_id_kommune"] = aalen
        st, t2 = req("https://api.abfall.io/?" + urllib.parse.urlencode({"key": k, "modus": MODUS, "waction": wa[0]}), args)
        print(st, re.sub(r"\s+", " ", t2)[:4000])


main()
