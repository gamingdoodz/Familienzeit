#!/usr/bin/env python3
"""Vorübergehende Probe: Stuttgarter Formular."""
import http.cookiejar, re, urllib.parse, urllib.request, datetime
cj = http.cookiejar.CookieJar()
op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))
U = "https://service.stuttgart.de/lhs-services/aws/abfuhrtermine"
t = op.open(urllib.request.Request(U, headers={"User-Agent": "FamilienZeit"})).read().decode()
form = re.search(r"<form.*?</form>", t, re.S)
print(re.sub(r"\s+", " ", form.group(0) if form else t)[:4000])
print("cookies", [c.name for c in cj])
heute = datetime.date.today()
felder = [(n, v) for n, v in re.findall(r'<input[^>]*type="hidden"[^>]*name="([^"]+)"[^>]*value="([^"]*)"', t)]
felder += [("calendar[street]", "Königstr."), ("calendar[streetnr]", "1"),
           ("calendar[datefrom]", heute.strftime("%d.%m.%Y")), ("calendar[dateto]", f"31.01.{heute.year + 1}")]
felder += [("calendar[wastetype][]", v) for v in re.findall(r'name="calendar\[wastetype\]\[\]"[^>]*value="([^"]*)"', t)]
felder += [("calendar[submit]", "")]
print("felder", felder)
try:
    r = op.open(urllib.request.Request(U, data=urllib.parse.urlencode(felder).encode(), headers={"User-Agent": "FamilienZeit"}))
    print(r.status, re.sub(r"\s+", " ", r.read().decode())[:3000])
except urllib.error.HTTPError as e:
    b = e.read().decode()
    i = b.find("awstable")
    print(e.code, re.sub(r"\s+", " ", b)[:300], "...", re.sub(r"\s+", " ", b[max(0, i - 200):i + 1500]) if i >= 0 else re.sub(r"\s+", " ", re.search(r"<form.*?</form>", b, re.S).group(0) if "<form" in b else b)[:3000])
