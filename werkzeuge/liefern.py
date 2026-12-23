"""Bringt neue Fassungen auf den FamilienZeit-Server (Workflow „Lieferung“).

Aufruf: python3 werkzeuge/liefern.py https://familienzeit-app.duckdns.org
Umgebung: ABRUF (Schlüssel für den Server), SCHLUESSEL (privater Schlüssel zum Unterschreiben, PEM), GH_TOKEN für gh.
Fragt erst, was der Server hat, und schickt nur, was fehlt: Server-Code, APK (Release „test“), Pakete.
Große Dateien gehen in Stücken von 4 MB, der Server setzt sie zusammen und prüft die Prüfsumme.
"""
import base64, hashlib, json, os, re, subprocess, sys, tempfile, time, urllib.error, urllib.request

TEIL = 4 * 1024 * 1024
A = "app/src/main/java/de/gamingdoodz/familienzeit/ui/"
PAKETE = [("sprachmodell-de", "vosk-model-small-de-0.15.zip", A + "sprache/Sprachmodell.kt"),
          ("texterkennung-de", "texterkennung-de.zip", A + "foto/Textmodell.kt")]


def anfrage(weg, daten=None, typ="application/octet-stream"):
    """Antwort als JSON. Bei Netzfehlern und kurz überlastetem Server mehrere Versuche."""
    for versuch in range(6):
        r = urllib.request.Request(BASIS + weg, data=daten, headers={"X-Abruf": os.environ["ABRUF"].strip(), "Content-Type": typ})
        try:
            with urllib.request.urlopen(r, timeout=60) as x:
                return json.loads(x.read())
        except urllib.error.HTTPError as e:
            if e.code not in (429, 500, 502, 503, 504) or versuch == 5:
                raise
            grund = f"HTTP {e.code} {e.read(200)}"
        except (urllib.error.URLError, OSError) as e:
            if versuch == 5:
                raise
            grund = str(e)
        print(f"  {weg}: {grund}, neuer Versuch", flush=True)
        time.sleep(10 * (versuch + 1))


def schicken(name, pfad, **angaben):
    summe, teile, beginn = hashlib.sha256(), 0, time.time()
    with open(pfad, "rb") as f:
        while stueck := f.read(TEIL):
            summe.update(stueck)
            anfrage(f"/api/familienzeit/lieferung/{name}/{teile}", stueck)
            teile += 1
            if teile % 5 == 1:
                print(f"  {name}: Stück {teile} nach {time.time() - beginn:.0f} s", flush=True)
    angaben.update(sha256=summe.hexdigest(), teile=teile)
    anfrage(f"/api/familienzeit/lieferung/{name}/fertig", json.dumps(angaben).encode(), "application/json")
    print(f"Geliefert: {name}, {os.path.getsize(pfad) / 1e6:.1f} MB in {time.time() - beginn:.0f} s", flush=True)


def git(*a):
    return subprocess.run(["git", *a], check=True, capture_output=True, text=True).stdout.strip()


def server_code(da, ordner):
    commit, zeit = git("log", "-1", "--format=%H %ct").split()
    if int(zeit) <= da["zeit"]:
        return print("Server-Code ist aktuell")
    paket, schluessel, sig = (os.path.join(ordner, n) for n in ("server.tar.gz", "s.pem", "sig"))
    git("archive", "--format=tar.gz", f"--add-virtual-file=LIEFERUNG:{commit} {zeit}\n", "-o", paket, "HEAD",
        "server", "app/src/main/resources/rezepte.json")
    with open(os.open(schluessel, os.O_WRONLY | os.O_CREAT, 0o600), "w") as f:
        f.write(os.environ["SCHLUESSEL"].strip() + "\n")
    try:
        subprocess.run(["openssl", "dgst", "-sha256", "-sigopt", "rsa_padding_mode:pss", "-sign", schluessel, "-out", sig, paket], check=True)
    finally:
        os.remove(schluessel)
    schicken("server.tar.gz", paket, unterschrift=base64.b64encode(open(sig, "rb").read()).decode())


def aus_release(release, name, ordner):
    subprocess.run(["gh", "release", "download", release, "-p", name, "-D", ordner, "--clobber"], check=True)
    return os.path.join(ordner, name)


def pakete(da, ordner):
    for release, name, quelle in PAKETE:
        soll = re.search(r'sha256 = "([0-9a-f]{64})"', open(quelle, encoding="utf-8").read()).group(1)
        if da.get(name, {}).get("sha256") == soll:
            print(f"{name} ist da")
            continue
        pfad = aus_release(release, name, ordner)
        if hashlib.sha256(open(pfad, "rb").read()).hexdigest() != soll:
            raise SystemExit(f"::error::{name}: Prüfsumme passt nicht zur App")
        schicken(name, pfad)


def apk(da, ordner):
    name = "FamilienZeit.apk"
    for versuch in range(5):  # der Build legt den Release jedes Mal neu an, dazwischen fehlt er kurz
        try:
            titel = subprocess.run(["gh", "release", "view", "test", "--json", "name", "--jq", ".name"], check=True, capture_output=True, text=True).stdout
            build = int(re.search(r"Build (\d+)", titel).group(1))
            if build <= da.get(name, {}).get("build", 0):
                return print(f"APK {build} ist da")
            pfad = aus_release("test", name, ordner)
            break
        except subprocess.CalledProcessError:
            if versuch == 4:
                raise
            time.sleep(60)
    schicken(name, pfad, build=build)


if __name__ == "__main__":
    BASIS = sys.argv[1].rstrip("/")
    try:
        stand = anfrage("/api/familienzeit/lieferung")
    except urllib.error.HTTPError as e:
        if e.code != 404:
            raise
        print("::warning::Der Server kennt die Lieferung noch nicht, er holt sich diese Fassung erst selbst.")
        sys.exit(0)
    with tempfile.TemporaryDirectory() as o:
        if os.environ.get("GITHUB_REF", "refs/heads/main") == "refs/heads/main":  # von anderen Zweigen nie Server-Code
            server_code(stand["server"], o)
        pakete(stand["dateien"], o)
        apk(stand["dateien"], o)
