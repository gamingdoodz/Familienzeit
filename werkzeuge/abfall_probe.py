#!/usr/bin/env python3
"""Vorübergehende Probe: Düsseldorf (AWISTA), Walddorfhäslach (Abfall+ v3), Aalen-Export (Abfall+ alt)."""
import json, re, sys, urllib.parse, urllib.request, html, datetime

UA = {"User-Agent": "FamilienZeit", "Accept-Encoding": "identity"}


def req(url, data=None, headers=None):
    h = dict(UA); h.update(headers or {})
    if isinstance(data, dict):
        data = urllib.parse.urlencode(data, doseq=True).encode()
    r = urllib.request.Request(url, data=data, headers=h)
    try:
        with urllib.request.urlopen(r, timeout=40) as a:
            return a.status, a.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")
    except Exception as e:
        return -1, str(e)


def awista():
    print("=== AWISTA Düsseldorf")
    st, t = req("https://www.awista-kommunal.de/abfallkalender")
    print("seite", st, len(t), t[:200].replace("\n", " "))
    chunks = list(dict.fromkeys(re.findall(r'src="(/_next/static/[^"?]+\.js)', t)))
    print("chunks", len(chunks))
    for c in chunks:
        st, js = req("https://www.awista-kommunal.de" + c)
        for m in re.finditer(r'"([0-9a-f]{40,})"[\s\S]{0,120}?searchAddressAction', js):
            a = m.group(1)
            st, r = req("https://www.awista-kommunal.de/abfallkalender", json.dumps(["Merkurstraße 45"]).encode(),
                        {"content-type": "text/plain;charset=UTF-8", "accept": "text/x-component", "next-action": a})
            print("aktion", a, st, r[:600].replace("\n", " | "))
            if st == 200:
                for z in r.splitlines():
                    if z.startswith("1:"):
                        p = json.loads(z[2:])
                        uid = (p.get("items") or [{}])[0].get("id") or p.get("addressIdForQuery")
                        st, ics = req(f"https://www.awista-kommunal.de/abfallkalender/{uid}/calendar.ics")
                        print("ics", st, ics[:500])
                        st, r2 = req("https://www.awista-kommunal.de/abfallkalender", json.dumps(["Merkur"]).encode(),
                                     {"content-type": "text/plain;charset=UTF-8", "accept": "text/x-component", "next-action": a})
                        print("nur Straße:", r2[:1500].replace("\n", " | "))
                        return


def gql(api, q, v=None):
    return req("https://widgets.abfall.io/graphql", json.dumps({"query": q, "variables": v or {}}).encode(),
               {"Content-Type": "application/json", "x-abfallplus-api-key": api})


def reutlingen():
    print("=== Walddorfhäslach")
    st, t = req("https://api.abfall.io/?key=15f69fab91c4cae50d9dbb5bcfd383f0")
    api = json.loads(t)["apiKey"]
    st, t = gql(api, "query{ cities { id name idHouseNumber districtsCount } }")
    c = [x for x in json.loads(t)["data"]["cities"] if "wald" in x["name"].lower()]
    print(c)
    cid = c[0]["id"]
    st, t = gql(api, "query D($id:ID!){ city(id:$id){ districts{ id name idHouseNumber } streets { id name idHouseNumber } } }", {"id": cid})
    print(t[:1500])
    d = json.loads(t)["data"]["city"]
    if d["districts"]:
        st, t = gql(api, "query D($id:ID!){ district(id:$id){ streets { id name idHouseNumber } } }", {"id": d["districts"][0]["id"]})
        print("district streets", t[:800])
    s = d["streets"][0] if d["streets"] else json.loads(t)["data"]["district"]["streets"][0]
    hn = s.get("idHouseNumber")
    if not hn:
        st, t = gql(api, "query H($s:ID!,$d:ID){ street(id:$s){ houseNumbers(idDistrict:$d){ id name } } }", {"s": s["id"], "d": None})
        print("hausnummern", t[:600])
        hn = json.loads(t)["data"]["street"]["houseNumbers"][0]["id"]
    st, t = gql(api, "query W($h:ID!){ houseNumber(id:$h){ wasteTypes{ id name } } }", {"h": hn})
    print("arten", t[:800])
    wt = [w["id"] for w in json.loads(t)["data"]["houseNumber"]["wasteTypes"]]
    heute = datetime.date.today()
    st, t = gql(api, "query A($h:ID!,$w:[ID],$a:Date,$b:Date){ appointments(idHouseNumber:$h, wasteTypes:$w, dateMin:$a, dateMax:$b, showInactive:false){ date wasteType{ id name } } }",
                {"h": hn, "w": wt, "a": heute.isoformat(), "b": (heute + datetime.timedelta(days=400)).isoformat()})
    print("termine", st, t[:800])
    st, t = gql(api, "query A($h:ID!,$a:Date,$b:Date){ appointments(idHouseNumber:$h, dateMin:$a, dateMax:$b){ date wasteType{ name } } }",
                {"h": hn, "a": heute.isoformat(), "b": (heute + datetime.timedelta(days=400)).isoformat()})
    print("termine ohne arten", st, t[:300])


def aalen():
    print("=== Aalen Export")
    k = "3ca331fb42d25e25f95014693ebcf855"
    M = "d6c5855a62cf32a4dadbc2831f0f295f"
    url = lambda w: "https://api.abfall.io/?" + urllib.parse.urlencode({"key": k, "modus": M, "waction": w})
    def hidden(t):
        out = {}
        for tag in re.findall(r"<input[^>]*>", t):
            a = dict(re.findall(r'([\w\-\[\]]+)="([^"]*)"', tag))
            if a.get("type") == "hidden" and "name" in a:
                out[a["name"]] = html.unescape(a.get("value", ""))
        return out
    st, t = req(url("init"), b"")
    args = hidden(t); args["f_id_kommune"] = "1316"
    st, t = req(url("auswahl_kommune_set"), args); args.update(hidden(t))
    opts = re.findall(r'<option value="([^"]*)">([^<]*)', t)
    s = next(v for v, n in opts if "Unterkochen" in n or n.startswith("Ebnater"))
    print("straße", s, [n for v, n in opts if v == s])
    args["f_id_strasse"] = s
    st, t = req(url("auswahl_strasse_set"), args); args.update(hidden(t))
    print("nach strasse", re.sub(r"\s+", " ", t)[:2500])
    heute = datetime.date.today()
    args["f_abfallarten_index_max"] = "0"; args["f_abfallarten"] = ""
    args["f_zeitraum"] = f"{heute:%Y%m%d}-{heute + datetime.timedelta(days=365):%Y%m%d}"
    st, t = req(url("export_ics"), args)
    print("ics", st, t[:1200])


for f in (aalen, reutlingen, awista):
    try:
        f()
    except Exception as e:
        print("FEHLER", f.__name__, e)
