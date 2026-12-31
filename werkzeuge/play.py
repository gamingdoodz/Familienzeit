#!/usr/bin/env python3
"""Google Play über die Android Publisher API pflegen (läuft im Workflow „Play“).

Aufgaben (Argumente, beliebig kombinierbar):
  eintrag   Store-Eintrag aus play/eintrag/ (Texte, Symbol, Feature-Grafik, Handy-Bilder, Kontakt)
  test      App Bundle in den geschlossenen Test (Track „alpha“) und Tester-Gruppe setzen
  intern    App Bundle in den internen Test
  datensicherheit  Angaben zur Datensicherheit aus play/datensicherheit.csv (Vorlage der Play Console)
  pruefen   nur anzeigen, was in Play steht (ändert nichts)
  freigabe  welche Version Google geprüft und veröffentlicht hat (ändert nichts in Play). Mit SERVER und ABRUF erfährt
            es der eigene Server, danach richtet sich der Hinweis „Neue Version verfügbar“ (Workflow „Freigabe“)

Umgebung: PLAY_JSON (Dienstkonto), AAB (Pfad), GRUPPE (Google-Gruppe, optional), KONTAKT (E-Mail, optional).
Solange die App noch nie veröffentlicht war, nimmt Google Releases nur als Entwurf an: dann wird „draft“ gesetzt
und in der Play Console muss der Release einmal von Hand überprüft und gestartet werden.
"""
import json
import os
import sys
import time
from pathlib import Path

from google.auth.transport.requests import AuthorizedSession
from google.oauth2 import service_account

PAKET = "de.gamingdoodz.familienzeit"
SPRACHE = "de-DE"
API = f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{PAKET}"
HOCH = f"https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/{PAKET}"
ORDNER = Path(__file__).resolve().parent.parent / "play"


def sitzung():
    info = json.loads(os.environ["PLAY_JSON"])
    cred = service_account.Credentials.from_service_account_info(
        info, scopes=["https://www.googleapis.com/auth/androidpublisher"])
    print(f"Dienstkonto: {info.get('client_email')}")
    return AuthorizedSession(cred)


def pruef(r, was):
    if r.status_code >= 300:
        print(f"::error::{was}: HTTP {r.status_code} {r.text[:800]}")
        raise SystemExit(1)
    return r.json() if r.content else {}


IMPRESSUM = "https://familienzeit-app.duckdns.org/impressum"


def text(name):
    return (ORDNER / "eintrag" / SPRACHE / f"{name}.txt").read_text(encoding="utf-8").strip()


def eintrag(s, e):
    t = {"language": SPRACHE, "title": text("titel"), "shortDescription": text("kurz"), "fullDescription": text("lang")}
    assert len(t["title"]) <= 30 and len(t["shortDescription"]) <= 80 and len(t["fullDescription"]) <= 4000
    pruef(s.put(f"{API}/edits/{e}/listings/{SPRACHE}", json=t), "Texte")
    print("Texte gesetzt")
    # Website im Store-Eintrag = Impressum (Anbieterkennzeichnung vor dem Herunterladen sichtbar).
    details = {"defaultLanguage": SPRACHE, "contactWebsite": IMPRESSUM}
    kontakt = os.environ.get("KONTAKT", "").strip()
    if kontakt:
        details["contactEmail"] = kontakt
    pruef(s.patch(f"{API}/edits/{e}/details", json=details), "Kontakt")
    print(f"Website: {IMPRESSUM}" + (f", Kontakt-E-Mail: {kontakt}" if kontakt else ""))
    bilder = ORDNER / "eintrag" / "bilder"
    for typ, dateien in (("icon", [bilder / "symbol.png"]),
                         ("featureGraphic", [bilder / "feature.png"]),
                         ("phoneScreenshots", sorted((bilder / "handy").glob("*.png")))):
        pruef(s.delete(f"{API}/edits/{e}/listings/{SPRACHE}/{typ}"), f"{typ} leeren")
        for d in dateien:
            pruef(s.post(f"{HOCH}/edits/{e}/listings/{SPRACHE}/{typ}?uploadType=media",
                         data=d.read_bytes(), headers={"Content-Type": "image/png"}), f"{typ} {d.name}")
        print(f"{typ}: {len(dateien)} Bild(er)")


def bundle(s, e):
    vorhanden = os.environ.get("VERSIONSCODE", "").strip()
    if vorhanden:
        print(f"App Bundle {vorhanden} liegt schon in Play, kein neuer Upload")
        return int(vorhanden)
    aab = Path(os.environ["AAB"])
    r = s.post(f"{HOCH}/edits/{e}/bundles?uploadType=media", data=aab.read_bytes(),
               headers={"Content-Type": "application/octet-stream"}, timeout=600)
    if r.status_code >= 300 and "already been used" in r.text:
        print("::notice::Dieses App Bundle ist schon in Play, nichts zu tun.")
        s.delete(f"{API}/edits/{e}")
        raise SystemExit(0)
    r = pruef(r, "App Bundle")
    print(f"App Bundle hochgeladen, Versionscode {r['versionCode']}")
    return r["versionCode"]


NEUERUNGEN = ORDNER.parent / "app" / "src" / "main" / "assets" / "neuerungen.txt"


def versionshinweise(text, grenze=500):
    """Play-Versionshinweise aus app/src/main/assets/neuerungen.txt: neueste wichtige Punkte, solange sie in die Grenze passen
    (Kleinigkeiten mit „- “ davor bleiben weg).
    Erst „Titel: Text“, passt das nicht mehr, nur noch Titel. Gleiche Regeln wie aktualisierung/Neuerungen.kt."""
    punkte, ausgaben = [], 0
    for zeile in (z.strip() for z in text.splitlines()):
        if not zeile or zeile.startswith("#"):
            continue
        if zeile.startswith("=="):
            ausgaben += 1
            continue
        if ausgaben and not zeile.startswith("- "):
            titel, _, erkl = (t.strip() for t in zeile.partition("|"))
            punkte.append((titel, erkl))
    zeilen = []
    for titel, erkl in punkte:
        for z in (f"• {titel}: {erkl}" if erkl else f"• {titel}", f"• {titel}"):
            if len("\n".join(zeilen + [z])) <= grenze:
                zeilen.append(z)
                break
        else:
            break
    return "\n".join(zeilen)


def release(s, e, track, code, entwurf):
    neu = ""
    if NEUERUNGEN.exists():
        neu = versionshinweise(NEUERUNGEN.read_text(encoding="utf-8"))
    if not neu:
        neu = (ORDNER / "neu" / f"whatsnew-{SPRACHE}").read_text(encoding="utf-8").strip()
    print(f"Versionshinweise ({len(neu)} Zeichen):\n{neu}")
    body = {"track": track, "releases": [{
        "name": f"{os.environ.get('VERSIONSNAME', '').strip() or code}",
        "versionCodes": [str(code)],
        "status": "draft" if entwurf else "completed",
        "releaseNotes": [{"language": SPRACHE, "text": neu}],
    }]}
    return s.put(f"{API}/edits/{e}/tracks/{track}", json=body)


def anzeigen(s, e):
    d = pruef(s.get(f"{API}/edits/{e}/details"), "Details")
    print(f"Details: Sprache {d.get('defaultLanguage')}, E-Mail {d.get('contactEmail')}, Web {d.get('contactWebsite')}, Telefon {d.get('contactPhone')}")
    for l in pruef(s.get(f"{API}/edits/{e}/listings"), "Einträge").get("listings", []):
        print(f"Eintrag {l.get('language')}: Titel „{l.get('title')}“ | Kurz „{l.get('shortDescription')}“ | Lang {len(l.get('fullDescription') or '')} Zeichen")
        for typ in ("icon", "featureGraphic", "phoneScreenshots", "sevenInchScreenshots", "tenInchScreenshots"):
            r = s.get(f"{API}/edits/{e}/listings/{l['language']}/{typ}")
            print(f"  {typ}: {len(r.json().get('images', [])) if r.ok else r.status_code}")
    for t in pruef(s.get(f"{API}/edits/{e}/tracks"), "Tracks").get("tracks", []):
        for r in t.get("releases", []):
            print(f"Track {t['track']}: {r.get('name')} {r.get('versionCodes')} {r.get('status')}")
    for track in ("internal", "alpha"):
        r = s.get(f"{API}/edits/{e}/testers/{track}")
        if r.ok:
            print(f"Tester {track}: Google-Gruppen {r.json().get('googleGroups', [])} (E-Mail-Listen zeigt die API nicht)")
        r = s.get(f"{API}/edits/{e}/countryAvailability/{track}")
        if r.ok:
            l = r.json()
            print(f"Länder {track}: {len(l.get('countries', []))} {[c.get('countryCode') for c in l.get('countries', [])][:20]}, Rest der Welt: {l.get('restOfWorld')}")
        else:
            print(f"Länder {track}: HTTP {r.status_code}")


def datensicherheit(s):
    csv_text = (ORDNER / "datensicherheit.csv").read_text(encoding="utf-8")
    pruef(s.post(f"{API}/dataSafety", json={"safetyLabels": csv_text}), "Datensicherheit")
    print("Datensicherheit gesetzt")


def veroeffentlicht(antwort):
    """Höchster Versionscode, den Google geprüft und veröffentlicht hat, sonst 0 (in Prüfung oder abgelehnt zählt nicht)."""
    return max((int(a["versionCode"]) for r in antwort.get("releases", [])
                if r.get("releaseLifecycleState") == "RELEASE_LIFECYCLE_STATE_PUBLISHED"
                for a in r.get("activeArtifacts", [])), default=0)


def freigabe(s):
    """Gemeldet wird, was alle bekommen: die öffentliche Version, vor der Veröffentlichung die im geschlossenen Test.
    Der Stand kommt ohne „edit“ aus, stört also keinen Upload. Achtung: Auch eine Einführung in Prozentschritten gilt
    als veröffentlicht, dann käme der Hinweis bei manchen zu früh (play.py veröffentlicht immer für alle)."""
    build = 0
    for track in ("production", "alpha"):
        r = s.get(f"{API}/tracks/{track}/releases")
        if r.status_code == 404:
            print(f"Track {track}: gibt es nicht")
            continue
        d = pruef(r, f"Freigabe {track}")
        for x in d.get("releases", []):
            print(f"Track {track}: {x.get('releaseName')} {[a.get('versionCode') for a in x.get('activeArtifacts', [])]} {x.get('releaseLifecycleState')}")
        build = build or veroeffentlicht(d)
    print(f"Freigegeben für alle: {build or 'noch nichts'}")
    server, abruf = os.environ.get("SERVER", "").rstrip("/"), os.environ.get("ABRUF", "").strip()
    if not (build and server and abruf):
        return
    import requests
    for versuch in range(5):
        try:
            r = requests.post(f"{server}/api/familienzeit/freigabe", json={"build": build}, headers={"X-Abruf": abruf}, timeout=60)
            if r.status_code < 300:
                print(f"Server: {r.text.strip()}")
                return
            grund = f"HTTP {r.status_code}"
        except requests.RequestException as f:
            grund = type(f).__name__
        print(f"Server: {grund}")
        time.sleep(20 * (versuch + 1))
    print("::error::Der Server hat die Freigabe nicht angenommen")
    raise SystemExit(1)


def main(aufgaben, entwurf=False):
    s = sitzung()
    if "freigabe" in aufgaben:
        freigabe(s)
        aufgaben = [a for a in aufgaben if a != "freigabe"]
        if not aufgaben:
            return
    if "datensicherheit" in aufgaben:
        datensicherheit(s)
        aufgaben = [a for a in aufgaben if a != "datensicherheit"]
        if not aufgaben:
            return
    e = pruef(s.post(f"{API}/edits"), "Bearbeitung öffnen")["id"]
    if "pruefen" in aufgaben:
        anzeigen(s, e)
    if "eintrag" in aufgaben:
        eintrag(s, e)
    tracks = [t for t, a in (("alpha", "test"), ("internal", "intern")) if a in aufgaben]
    if tracks:
        code = bundle(s, e)
        for track in tracks:
            r = release(s, e, track, code, entwurf)
            if r.status_code >= 300 and "draft" in r.text.lower():
                print("App ist noch ein Entwurf: Release wird als Entwurf angelegt.")
                entwurf = True
                r = release(s, e, track, code, entwurf)
            pruef(r, f"Release {track}")
            print(f"Release {code} in {track} ({'Entwurf' if entwurf else 'gestartet'})")
    gruppe = os.environ.get("GRUPPE", "").strip()
    if "test" in aufgaben and gruppe:
        pruef(s.put(f"{API}/edits/{e}/testers/alpha", json={"googleGroups": [gruppe]}), "Tester")
        print(f"Tester-Gruppe: {gruppe}")
    if aufgaben == ["pruefen"]:
        s.delete(f"{API}/edits/{e}")
        return
    r = s.post(f"{API}/edits/{e}:commit")
    if r.status_code >= 300 and "draft" in r.text.lower() and not entwurf and tracks:
        print("App ist noch ein Entwurf: Release wird als Entwurf angelegt.")
        s.delete(f"{API}/edits/{e}")
        return main([a for a in aufgaben if a != "pruefen"], entwurf=True)
    if r.status_code >= 300 and "changesNotSentForReview" in r.text:
        r = s.post(f"{API}/edits/{e}:commit?changesNotSentForReview=true")
    pruef(r, "Speichern")
    print("Gespeichert.")
    if entwurf:
        print("::notice::Release liegt als Entwurf in der Play Console: dort einmal öffnen, „Überprüfen“ und „Einführung starten“.")


if __name__ == "__main__":
    main(sys.argv[1:] or ["pruefen"])
