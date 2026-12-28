#!/usr/bin/env python3
"""Store-Bilder für Google Play aus den App-Bildern (Workflow „Bilder“, Zweig `bilder`).

Aufruf:  python3 werkzeuge/storebilder.py <ordner mit den App-Bildern>
Braucht: Playwright mit Chromium (Node), Schrift Nunito aus app/src/main/res/font.

Schreibt play/eintrag/bilder/handy/*.png (1080 x 1920, ein Bild quer 1920 x 1080), play/eintrag/bilder/faltbar/*.png
(aufklappbare Handys, siehe Test StoreBilder) und play/eintrag/bilder/feature.png (1024 x 500).
Die Bilder in faltbar/ nimmt Google nur in der Play Console an (die API kennt sie noch nicht, Stand 12/2026).
"""
import json
import os
import shutil
import subprocess
import sys
import tempfile

WURZEL = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ZIEL = os.path.join(WURZEL, "play/eintrag/bilder")
SCHRIFT = os.path.join(WURZEL, "app/src/main/res/font")

BILDER = [
    ("bild_1_woche_hell", "h_1_woche", "Die ganze Familie auf einen Blick", "Jede Person mit eigener Farbe. Heute ist immer klar markiert.", False),
    ("bild_2_planer_hell", "h_2_planer", "Wer hat wann was?", "Tage als Zeilen, jede Person eine Spalte. Wie der Planer an der Wand.", False),
    ("bild_3_termin_hell", "h_6_neuer_termin", "Termine in Sekunden", "Für mehrere Personen, mit Erinnerung, Ort und wer bringt oder abholt.", False),
    ("bild_4_einkauf_hell", "h_10_einkauf", "Gemeinsam einkaufen", "Live geteilt, nach Abteilungen sortiert, mit klugen Vorschlägen.", False),
    ("bild_5_aufgaben_hell", "h_11_aufgaben", "Aufgaben mit Sternen", "Kinder haken selbst ab und sammeln Sterne für die Woche.", False),
    ("bild_6_kinder_hell", "15_kinder_hell", "Extra für Kinder", "Bilder statt Text: heute, morgen und wie oft noch schlafen.", False),
    ("bild_7_woche_dunkel", "1_woche_dunkel", "Auch abends angenehm", "Heller und dunkler Modus, große klare Schrift. Kostenlos und ohne Werbung.", True),
]

SEITE = """<!DOCTYPE html><html><head><meta charset="utf-8"><style>
@font-face { font-family: N; font-weight: 600; src: url('file://%(schrift)s/nunito_semibold.ttf'); }
@font-face { font-family: N; font-weight: 700; src: url('file://%(schrift)s/nunito_bold.ttf'); }
@font-face { font-family: N; font-weight: 800 900; src: url('file://%(schrift)s/nunito_extrabold.ttf'); }
* { margin: 0; box-sizing: border-box; }
body { width: 1080px; height: 1920px; overflow: hidden; font-family: N, sans-serif;
  background: %(grund)s; position: relative; }
.kreis { position: absolute; border-radius: 50%%; }
h1 { font-size: 84px; font-weight: 900; line-height: 1.08; color: %(titel)s; text-align: center; padding: 120px 70px 0; letter-spacing: -1px; }
p { font-size: 40px; font-weight: 600; line-height: 1.35; color: %(text)s; text-align: center; padding: 30px 110px 0; }
.handy { position: absolute; left: 140px; top: 560px; width: 800px; height: 1600px; border-radius: 86px;
  background: #1A2421; padding: 20px; box-shadow: 0 40px 90px rgba(20,50,44,.28); }
.handy img { width: 760px; height: 1520px; border-radius: 68px; object-fit: cover; object-position: top; display: block; }
</style></head><body>
<div class="kreis" style="width:120px;height:120px;background:#E6894B;left:-30px;top:700px;opacity:.85"></div>
<div class="kreis" style="width:60px;height:60px;background:#5B8DD6;right:60px;top:900px;opacity:.85"></div>
<div class="kreis" style="width:80px;height:80px;background:#D9668F;left:50px;top:1350px;opacity:.85"></div>
<div class="kreis" style="width:44px;height:44px;background:#F0A202;right:40px;top:1500px;opacity:.9"></div>
<h1>%(ueberschrift)s</h1><p>%(unterzeile)s</p>
<div class="handy"><img src="file://%(bild)s"></div>
</body></html>"""

FEATURE = """<!DOCTYPE html><html><head><meta charset="utf-8"><style>
@font-face { font-family: N; font-weight: 600; src: url('file://%(schrift)s/nunito_semibold.ttf'); }
@font-face { font-family: N; font-weight: 700; src: url('file://%(schrift)s/nunito_bold.ttf'); }
@font-face { font-family: N; font-weight: 800 900; src: url('file://%(schrift)s/nunito_extrabold.ttf'); }
* { margin: 0; box-sizing: border-box; }
body { width: 1024px; height: 500px; overflow: hidden; font-family: N, sans-serif; position: relative;
  background: linear-gradient(135deg, #2E8576 0%%, #1B5C51 60%%, #154A41 100%%); color: white; }
.links { position: absolute; left: 64px; top: 112px; }
.kopf { display: flex; align-items: center; gap: 22px; }
.kopf img { width: 92px; height: 92px; border-radius: 24px; box-shadow: 0 8px 24px rgba(0,0,0,.25); }
.kopf span { font-size: 64px; font-weight: 900; letter-spacing: -1px; }
.satz { font-size: 30px; font-weight: 600; margin-top: 28px; line-height: 1.3; opacity: .95; }
.chips { display: flex; gap: 10px; margin-top: 30px; }
.chips span { background: rgba(255,255,255,.16); border-radius: 30px; padding: 9px 18px; font-size: 20px; font-weight: 700; }
.handy { position: absolute; left: 640px; top: 40px; width: 330px; height: 660px; border-radius: 44px; background: #10201C;
  padding: 10px; transform: rotate(6deg); box-shadow: 0 30px 60px rgba(0,0,0,.35); }
.handy img { width: 310px; height: 640px; border-radius: 36px; object-fit: cover; object-position: top; display: block; }
.kreis { position: absolute; border-radius: 50%%; }
</style></head><body>
<div class="kreis" style="width:26px;height:26px;background:#E6894B;left:540px;top:70px"></div>
<div class="kreis" style="width:14px;height:14px;background:#D9668F;left:520px;top:300px"></div>
<div class="kreis" style="width:18px;height:18px;background:#5B8DD6;left:598px;top:400px"></div>
<div class="links">
  <div class="kopf"><img src="file://%(symbol)s"><span>FamilienZeit</span></div>
  <div class="satz">Der Familienkalender,<br>den alle sofort verstehen.</div>
  <div class="chips"><span>Kostenlos</span><span>Ohne Anmeldung</span><span>Ohne Werbung</span></div>
</div>
<div class="handy"><img src="file://%(bild)s"></div>
</body></html>"""


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    quelle = os.path.abspath(sys.argv[1])
    arbeit = tempfile.mkdtemp()
    auftraege = []
    handy = os.path.join(ZIEL, "handy")
    for alt in os.listdir(handy):
        if alt.endswith(".png"):
            os.remove(os.path.join(handy, alt))
    for name, bild, ueberschrift, unterzeile, dunkel in BILDER:
        html = SEITE % {
            "schrift": SCHRIFT,
            "grund": "linear-gradient(180deg,#1F2A27 0%,#121816 100%)" if dunkel else "linear-gradient(180deg,#FBF8F3 0%,#EEF5F2 100%)",
            "titel": "#E9F3EF" if dunkel else "#1B5C51",
            "text": "#B7C9C3" if dunkel else "#4E5F5A",
            "ueberschrift": ueberschrift,
            "unterzeile": unterzeile,
            "bild": os.path.join(quelle, bild + ".png"),
        }
        pfad = os.path.join(arbeit, name + ".html")
        open(pfad, "w", encoding="utf-8").write(html)
        auftraege.append((pfad, os.path.join(handy, name + ".png"), 1080, 1920))
    pfad = os.path.join(arbeit, "feature.html")
    open(pfad, "w", encoding="utf-8").write(FEATURE % {
        "schrift": SCHRIFT,
        "symbol": os.path.join(ZIEL, "symbol.png"),
        "bild": os.path.join(quelle, "h_1_woche.png"),
    })
    auftraege.append((pfad, os.path.join(ZIEL, "feature.png"), 1024, 500))

    js = """
const {chromium} = require('playwright');
(async () => {
  const b = await chromium.launch();
  for (const [html, png, w, h] of %s) {
    const p = await b.newPage({viewport: {width: w, height: h}, deviceScaleFactor: 1});
    await p.goto('file://' + html);
    await p.waitForTimeout(300);
    await p.screenshot({path: png});
    await p.close();
  }
  await b.close();
})();
""" % json.dumps(auftraege)
    skript = os.path.join(arbeit, "zeichnen.js")
    open(skript, "w").write(js)
    subprocess.run(["node", skript], check=True)
    # Aufklappbare Handys und Handy quer: reine App-Bilder, schon im verlangten Format
    faltbar = os.path.join(ZIEL, "faltbar")
    shutil.rmtree(faltbar, ignore_errors=True)
    os.makedirs(faltbar)
    kopien = [(d, os.path.join(faltbar, d.removeprefix("store_falt_"))) for d in sorted(os.listdir(quelle)) if d.startswith("store_falt_")]
    kopien.append(("store_quer_16zu9.png", os.path.join(handy, "bild_8_quer_hell.png")))
    for name, ziel in kopien:
        shutil.copyfile(os.path.join(quelle, name), ziel)
    print("\n".join([a[1] for a in auftraege] + [z for _, z in kopien]))


if __name__ == "__main__":
    main()
