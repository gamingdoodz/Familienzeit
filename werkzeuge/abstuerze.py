#!/usr/bin/env python3
"""Absturzberichte aus Google Play (Android vitals) ins Log schreiben (Workflow „Abstürze“).

Nutzt die Play Developer Reporting API mit demselben Dienstkonto wie werkzeuge/play.py.
Umgebung: PLAY_JSON (Dienstkonto). Die API muss im Cloud-Projekt des Dienstkontos eingeschaltet sein.
"""
import datetime
import json
import os

from google.auth.transport.requests import AuthorizedSession
from google.oauth2 import service_account

PAKET = "de.gamingdoodz.familienzeit"
TAGE = 28  # ohne Zeitraum liefert die API nur die letzten Stunden: „0 Berichte“ hieße dann nichts
API = f"https://playdeveloperreporting.googleapis.com/v1beta1/apps/{PAKET}"


def zeitraum():
    """Die letzten TAGE Tage in UTC, Ende = volle Stunde."""
    ende = datetime.datetime.now(datetime.timezone.utc)
    p = {}
    for name, t in (("startTime", ende - datetime.timedelta(days=TAGE)), ("endTime", ende)):
        p.update({f"interval.{name}.year": t.year, f"interval.{name}.month": t.month, f"interval.{name}.day": t.day,
                  f"interval.{name}.hours": t.hour, f"interval.{name}.timeZone.id": "UTC"})
    return p


def main():
    info = json.loads(os.environ["PLAY_JSON"])
    cred = service_account.Credentials.from_service_account_info(
        info, scopes=["https://www.googleapis.com/auth/playdeveloperreporting"])
    s = AuthorizedSession(cred)

    r = s.get(f"{API}/errorIssues:search", params={"pageSize": 50, **zeitraum()})
    print(f"errorIssues: HTTP {r.status_code}")
    if r.status_code >= 300:
        print(r.text[:2000])
    else:
        for i in r.json().get("issues", []):
            print("=" * 80)
            print(json.dumps(i, indent=1, ensure_ascii=False)[:3000])

    spanne = zeitraum()  # beim Blättern gleich lassen
    seite = None
    n = 0
    while n < 60:
        p = {"pageSize": 20, **spanne}
        if seite:
            p["pageToken"] = seite
        r = s.get(f"{API}/errorReports:search", params=p)
        print(f"errorReports: HTTP {r.status_code}")
        if r.status_code >= 300:
            print(r.text[:2000])
            break
        d = r.json()
        for rep in d.get("errorReports", []):
            n += 1
            print("#" * 80)
            print(f"Typ: {rep.get('type')}  Zeit: {rep.get('eventTime')}  Issue: {rep.get('issue')}")
            print(f"Gerät: {json.dumps(rep.get('deviceModel'), ensure_ascii=False)}  OS: {rep.get('osVersion')}  App: {rep.get('appVersion')}")
            print(rep.get("reportText", "")[:6000])
        seite = d.get("nextPageToken")
        if not seite:
            break
    print(f"{n} Berichte in den letzten {TAGE} Tagen")


if __name__ == "__main__":
    main()
