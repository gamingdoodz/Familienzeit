#!/usr/bin/env python3
"""Lizenz-Wache: prüft jede Woche, ob sich Lizenzen oder Nutzungsbedingungen der freien Quellen geändert haben.

Aufruf: python3 werkzeuge/lizenzwache.py <stand-ordner> <bericht.md>
- Quellen aus werkzeuge/lizenzwache.json (Texte und Webseiten) und alle Bibliotheken aus gradle/libs.versions.toml
  (Lizenz laut Maven-Beschreibung, .pom).
- <stand-ordner> hält den letzten Stand (Zweig `lizenzwache`): stand.json mit Prüfsummen und je Quelle der Text.
- Schreibt <bericht.md>, wenn sich etwas geändert hat, eine Bibliothek eine unbekannte Lizenz hat oder eine Quelle
  dreimal hintereinander nicht erreichbar war. Sonst wird keine Datei geschrieben. Der Workflow macht daraus ein Issue.
Beim allerersten Lauf wird nur der Stand gemerkt.
"""
import difflib
import hashlib
import html
import json
import os
import re
import sys
import time
import tomllib
import urllib.request

WURZEL = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
UA = {"User-Agent": "FamilienZeit-Lizenzwache/1.0 (+https://github.com/gamingdoodz/Familienzeit)"}
MAVEN = ["https://maven.google.com/", "https://repo1.maven.org/maven2/"]


def holen(url, versuche=3):
    letzter = None
    for i in range(versuche):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as a:
                return a.read().decode("utf-8", "replace")
        except Exception as e:  # noqa: BLE001
            letzter = e
            if getattr(e, "code", 0) == 404:
                break
            time.sleep(5 * (i + 1))
    raise RuntimeError(f"{url}: {letzter}")


def sichtbarer_text(roh, marken=("article", "main")):
    """Sichtbarer Text einer Webseite, nur der Hauptteil (<article> oder <main>), eine Zeile je Absatz/Tabellenzeile."""
    for marke in marken:
        m = re.search(rf"<{marke}\b.*?</{marke}>", roh, re.S | re.I)
        if m:
            roh = m.group(0)
            break
    roh = re.sub(r"<(script|style|noscript|svg|nav|footer)\b.*?</\1>", " ", roh, flags=re.S | re.I)
    roh = re.sub(r"<!--.*?-->", " ", roh, flags=re.S)
    roh = re.sub(r"<(br|/p|/tr|/li|/h[1-6]|/div|/section|/td)\b[^>]*>", "\n", roh, flags=re.I)
    roh = re.sub(r"<[^>]+>", " ", roh)
    roh = html.unescape(roh)
    zeilen = [re.sub(r"\s+", " ", z).strip() for z in roh.split("\n")]
    return "\n".join(z for z in zeilen if z)


def text_einer_quelle(q):
    roh = holen(q["url"])
    text = sichtbarer_text(roh, q.get("teil", ["article", "main"])) if q.get("art") == "html" else "\n".join(z.rstrip() for z in roh.replace("\r", "").split("\n")).strip()
    if q.get("suche"):
        wort = q["suche"].lower()
        text = "\n".join(z for z in text.split("\n") if wort in z.lower())
        if not text:
            raise RuntimeError(f"„{q['suche']}“ steht nicht mehr auf der Seite")
    if q.get("muss") and q["muss"].lower() not in text.lower():
        raise RuntimeError(f"„{q['muss']}“ steht nicht auf der Seite, vielleicht ist sie umgebaut")
    return text


def bibliotheken():
    """(name, gruppe, artefakt, version) aus gradle/libs.versions.toml; Compose-Teile ohne Version über die BOM."""
    with open(os.path.join(WURZEL, "gradle/libs.versions.toml"), "rb") as f:
        t = tomllib.load(f)
    versionen = t.get("versions", {})
    erg = []
    for name, b in t.get("libraries", {}).items():
        if not isinstance(b, dict) or "module" not in b:
            continue
        v = b.get("version")
        if isinstance(v, dict):
            v = v.get("ref") and versionen.get(v["ref"])
        elif "version.ref" in b:
            v = versionen.get(b["version.ref"])
        if not v:
            continue  # Version kommt aus der BOM, die BOM selbst wird geprüft
        g, a = b["module"].split(":")
        erg.append((name, g, a, str(v)))
    return erg


def lizenz_aus_pom(g, a, v, tiefe=0):
    pfad = f"{g.replace('.', '/')}/{a}/{v}/{a}-{v}.pom"
    pom = None
    for basis in MAVEN:
        try:
            pom = holen(basis + pfad, versuche=2)
            break
        except RuntimeError:
            continue
    if pom is None:
        raise RuntimeError(f"keine Maven-Beschreibung für {g}:{a}:{v}")
    namen = re.findall(r"<license>.*?<name>\s*(.*?)\s*</name>", pom, re.S)
    if namen:
        return ", ".join(sorted(set(namen)))
    eltern = re.search(r"<parent>.*?<groupId>(.*?)</groupId>.*?<artifactId>(.*?)</artifactId>.*?<version>(.*?)</version>", pom, re.S)
    if eltern and tiefe < 3:
        return lizenz_aus_pom(*[x.strip() for x in eltern.groups()], tiefe=tiefe + 1)
    return "(keine Angabe)"


def pruefsumme(text):
    return hashlib.sha256(text.encode()).hexdigest()


def dateiname(name):
    return re.sub(r"[^a-z0-9]+", "-", name.lower()).strip("-")[:60] + ".txt"


def main():
    stand_ordner, bericht_datei = sys.argv[1], sys.argv[2]
    os.makedirs(os.path.join(stand_ordner, "texte"), exist_ok=True)
    stand_pfad = os.path.join(stand_ordner, "stand.json")
    stand = json.load(open(stand_pfad)) if os.path.exists(stand_pfad) else {}
    erster_lauf = not stand
    with open(os.path.join(WURZEL, "werkzeuge/lizenzwache.json")) as f:
        einstellungen = json.load(f)
    erlaubt = [e.lower() for e in einstellungen["erlaubte_lizenzen"]]

    aenderungen, warnungen = [], []
    neu = {}

    for q in einstellungen["quellen"]:
        alt = stand.get(q["name"], {})
        try:
            text = text_einer_quelle(q)
        except Exception as e:  # noqa: BLE001
            fehler = alt.get("fehler", 0) + 1
            neu[q["name"]] = {**alt, "fehler": fehler}
            print(f"FEHLER {q['name']}: {e}")
            if fehler == 3:
                warnungen.append(f"- **{q['name']}** ist seit drei Wochen nicht erreichbar ({e}). Vielleicht ist die Seite umgezogen: {q['url']}")
            continue
        summe = pruefsumme(text)
        datei = dateiname(q["name"])
        neu[q["name"]] = {"summe": summe, "url": q["url"], "datei": datei, "fehler": 0}
        alter_text_pfad = os.path.join(stand_ordner, "texte", datei)
        if alt.get("summe") and alt["summe"] != summe:
            alter_text = open(alter_text_pfad).read() if os.path.exists(alter_text_pfad) else ""
            diff = "\n".join(difflib.unified_diff(alter_text.split("\n"), text.split("\n"), "vorher", "jetzt", lineterm="", n=2))
            if len(diff) > 6000:
                diff = diff[:6000] + "\n… (gekürzt)"
            aenderungen.append(f"### {q['name']}\n{q['url']}\n\n```diff\n{diff}\n```")
        elif not alt.get("summe") and not erster_lauf:
            print(f"neu beobachtet: {q['name']}")
        with open(alter_text_pfad, "w") as f:
            f.write(text)

    for name, g, a, v in bibliotheken():
        schluessel = f"bibliothek:{g}:{a}"
        alt = stand.get(schluessel, {})
        try:
            lizenz = lizenz_aus_pom(g, a, v)
        except Exception as e:  # noqa: BLE001
            print(f"FEHLER {schluessel}: {e}")
            neu[schluessel] = alt
            continue
        neu[schluessel] = {"lizenz": lizenz, "version": v}
        bekannt = any(e in lizenz.lower() for e in erlaubt)
        if alt.get("lizenz") and alt["lizenz"] != lizenz:
            aenderungen.append(f"### Bibliothek {g}:{a}\nLizenz vorher: {alt['lizenz']} (Version {alt.get('version')})\nLizenz jetzt: **{lizenz}** (Version {v})")
        elif not bekannt and (alt.get("lizenz") != lizenz):
            warnungen.append(f"- Bibliothek **{g}:{a}:{v}** hat die Lizenz „{lizenz}“. Bitte prüfen, ob sie für eine kostenlose Play-App passt.")
        if not alt and not erster_lauf:
            warnungen.append(f"- Neue Bibliothek **{g}:{a}:{v}** ({lizenz}): in Einstellungen → Über die App → Lizenzen und Quellen (Lizenzen.kt) und unter /lizenzen eintragen.")

    with open(stand_pfad, "w") as f:
        json.dump(neu, f, ensure_ascii=False, indent=1, sort_keys=True)

    if erster_lauf:
        print(f"Erster Lauf: Stand von {len(neu)} Quellen gemerkt, kein Bericht.")
        return
    if not aenderungen and not warnungen:
        print("Keine Änderungen.")
        return
    teile = ["Die wöchentliche Lizenz-Wache hat etwas gefunden. Meist ist es harmlos (neue Jahreszahl, Umformulierung). "
             "Wichtig ist es, wenn eine Quelle nicht mehr frei ist, kommerzielle Nutzung oder Apps verbietet oder eine neue Namensnennung verlangt.\n"
             "Was dann zu tun ist: Nur wenn das so ist, muss die Quelle aus der App oder die Namensnennung angepasst werden, dafür brauchst du jemanden, der programmieren kann. "
             "Sonst nichts tun und unten auf „Close issue“ tippen.\n"]
    if aenderungen:
        teile.append("## Geändert\n\n" + "\n\n".join(aenderungen))
    if warnungen:
        teile.append("## Hinweise\n\n" + "\n".join(warnungen))
    with open(bericht_datei, "w") as f:
        f.write("\n\n".join(teile) + "\n")
    print(f"Bericht geschrieben: {len(aenderungen)} Änderungen, {len(warnungen)} Hinweise.")


if __name__ == "__main__":
    main()
