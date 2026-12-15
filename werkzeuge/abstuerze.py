#!/usr/bin/env python3
"""Absturzberichte aus Google Play (Android vitals) ins Log schreiben (Workflow „Abstürze“).

Nutzt die Play Developer Reporting API mit demselben Dienstkonto wie werkzeuge/play.py.
Umgebung: PLAY_JSON (Dienstkonto). Die API muss im Cloud-Projekt des Dienstkontos eingeschaltet sein.
"""
import json
import os

from google.auth.transport.requests import AuthorizedSession
from google.oauth2 import service_account

PAKET = "de.gamingdoodz.familienzeit"
API = f"https://playdeveloperreporting.googleapis.com/v1beta1/apps/{PAKET}"


def main():
    info = json.loads(os.environ["PLAY_JSON"])
    cred = service_account.Credentials.from_service_account_info(
        info, scopes=["https://www.googleapis.com/auth/playdeveloperreporting"])
    s = AuthorizedSession(cred)

    r = s.get(f"{API}/errorIssues:search", params={"pageSize": 50})
    print(f"errorIssues: HTTP {r.status_code}")
    if r.status_code >= 300:
        print(r.text[:2000])
    else:
        for i in r.json().get("issues", []):
            print("=" * 80)
            print(json.dumps(i, indent=1, ensure_ascii=False)[:3000])

    seite = None
    n = 0
    while n < 60:
        p = {"pageSize": 20}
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
    print(f"{n} Berichte")


if __name__ == "__main__":
    main()
