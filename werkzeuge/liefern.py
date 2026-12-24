"""Bringt neue Fassungen auf den FamilienZeit-Server (Workflow „Lieferung“).

Aufruf: python3 werkzeuge/liefern.py https://familienzeit-app.duckdns.org
Umgebung: ABRUF (Schlüssel für den Server), SCHLUESSEL (privater Schlüssel zum Unterschreiben, PEM),
GH_TOKEN und GITHUB_REPOSITORY.
Fragt erst, was der Server hat. Für alles, was fehlt, bekommt er eine Adresse bei GitHub, die nur wenige Minuten und
nur für diese eine Datei gilt, und lädt sie selbst (Hochladen von hier wäre viel langsamer). Quelle sind die Releases:
„lieferung“ (Server-Code, legt dieses Programm an), „test“ (APK), „sprachmodell-de“ und „texterkennung-de“.
"""
import base64, hashlib, json, os, re, subprocess, sys, tempfile, time, urllib.error, urllib.request

A = "app/src/main/java/de/gamingdoodz/familienzeit/ui/"
PAKETE = [("sprachmodell-de", "vosk-model-small-de-0.15.zip", A + "sprache/Sprachmodell.kt"),
          ("texterkennung-de", "texterkennung-de.zip", A + "foto/Textmodell.kt")]
REPO = os.environ.get("GITHUB_REPOSITORY", "gamingdoodz/familienzeit")
GEDULD = 50 * 60


def anfrage(weg, daten=None):
    """Antwort des Servers als JSON. Bei Netzfehlern und kurz überlastetem Server mehrere Versuche."""
    for versuch in range(6):
        r = urllib.request.Request(BASIS + weg, data=json.dumps(daten).encode() if daten else None,
                                   headers={"X-Abruf": os.environ["ABRUF"].strip(), "Content-Type": "application/json"})
        try:
            with urllib.request.urlopen(r, timeout=60) as x:
                return json.loads(x.read())
        except urllib.error.HTTPError as e:
            if e.code not in (429, 500, 502, 503, 504) or versuch == 5:
                raise
            grund = f"HTTP {e.code}"
        except (urllib.error.URLError, OSError) as e:
            if versuch == 5:
                raise
            grund = e
        print(f"  Server: {grund}, neuer Versuch", flush=True)
        time.sleep(10 * (versuch + 1))


def gh(*a):
    return subprocess.run(["gh", *a], check=True, capture_output=True, text=True).stdout


def release(marke):
    return json.loads(gh("api", f"repos/{REPO}/releases/tags/{marke}"))


def datei(rel, name):
    return next(a for a in rel["assets"] if a["name"] == name)


class OhneWeiterleitung(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *_):
        return None


def adresse(asset):
    """Kurz gültige Adresse der Datei, ohne Zugangsdaten."""
    r = urllib.request.Request(asset["url"], headers={"Authorization": "Bearer " + os.environ["GH_TOKEN"], "Accept": "application/octet-stream"})
    try:
        urllib.request.build_opener(OhneWeiterleitung).open(r, timeout=60)
    except urllib.error.HTTPError as e:
        if e.code in (301, 302, 307):
            return e.headers["Location"]
        raise
    raise SystemExit("::error::GitHub nennt keine Adresse für " + asset["name"])


def holen_lassen(asset, **angaben):
    name, beginn, fehler, zuletzt = asset["name"], time.time(), 0, ""
    angaben["groesse"] = asset["size"]
    angaben["sha256"] = asset["digest"].removeprefix("sha256:")
    angaben["url"] = adresse(asset)
    while True:
        d = anfrage(f"/api/familienzeit/lieferung/{name}", angaben)
        if d.get("fertig"):
            return print(f"Geliefert: {name}, {asset['size'] / 1e6:.1f} MB in {time.time() - beginn:.0f} s", flush=True)
        if d.get("fehler"):
            # Kommen Stücke dazu, geht es weiter; viermal ohne Fortschritt ist Schluss
            fehler = fehler + 1 if d["fehler"].split(" von ")[0] == zuletzt else 1
            zuletzt = d["fehler"].split(" von ")[0]
            print(f"  {name} nach {time.time() - beginn:.0f} s: {d['fehler'].strip()}", flush=True)
            if fehler == 4:
                raise SystemExit(f"::error::{name} kam nicht an")
            angaben["url"] = adresse(asset)
        if time.time() - beginn > GEDULD:
            raise SystemExit(f"::error::{name}: dauert zu lange")
        time.sleep(3 if time.time() - beginn < 30 else 10)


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
    try:
        release("lieferung")
    except subprocess.CalledProcessError:
        gh("release", "create", "lieferung", "-R", REPO, "--prerelease", "--target", "main", "--title", "Server-Code für die Lieferung",
           "--notes", "Zwischenablage des Workflows „Lieferung“, immer nur die neueste Fassung.")
    gh("release", "upload", "lieferung", paket, "-R", REPO, "--clobber")
    holen_lassen(datei(release("lieferung"), "server.tar.gz"), unterschrift=base64.b64encode(open(sig, "rb").read()).decode())


def anbieter(da):
    """Name für Impressum und Datenschutz. Steht nur verschlüsselt im Repository und nie im Protokoll."""
    name = subprocess.run([os.path.join(os.path.dirname(__file__), "anbieter.sh")], check=True, capture_output=True, text=True).stdout.strip()
    soll, beginn = hashlib.sha256(name.encode()).hexdigest(), time.time()
    if da == soll:
        return print("Anbieter ist da")
    while True:
        try:
            if anfrage("/api/familienzeit/anbieter", {"name": name})["anbieter"] != soll:
                raise SystemExit("::error::Anbieter kam falsch an")
            return print("Anbieter geliefert")
        except urllib.error.HTTPError as e:
            # 404: der neue Server-Code läuft noch nicht (aktualisieren.sh kommt alle 10 Minuten und wartet auf die Serverabsprache)
            if e.code != 404 or time.time() - beginn > GEDULD:
                raise
        time.sleep(30)


def pakete(da):
    for marke, name, quelle in PAKETE:
        soll = re.search(r'sha256 = "([0-9a-f]{64})"', open(quelle, encoding="utf-8").read()).group(1)
        if da.get(name, {}).get("sha256") == soll:
            print(f"{name} ist da")
            continue
        asset = datei(release(marke), name)
        if asset["digest"] != "sha256:" + soll:
            raise SystemExit(f"::error::{name}: Prüfsumme passt nicht zur App")
        holen_lassen(asset)


def apk(da):
    name = "FamilienZeit.apk"
    for versuch in range(5):  # der Build legt den Release jedes Mal neu an, dazwischen fehlt er kurz
        try:
            rel = release("test")
            asset = datei(rel, name)
            break
        except (subprocess.CalledProcessError, StopIteration):
            if versuch == 4:
                raise
            time.sleep(60)
    build = int(re.search(r"Build (\d+)", rel["name"]).group(1))
    if build <= da.get(name, {}).get("build", 0):
        return print(f"APK {build} ist da")
    holen_lassen(asset, build=build)


if __name__ == "__main__":
    BASIS = sys.argv[1].rstrip("/")
    stand = anfrage("/api/familienzeit/lieferung")
    with tempfile.TemporaryDirectory() as o:
        if os.environ.get("GITHUB_REF", "refs/heads/main") == "refs/heads/main":  # von anderen Zweigen nie Server-Code
            server_code(stand["server"], o)
    pakete(stand["dateien"])
    apk(stand["dateien"])
    if os.environ.get("GITHUB_REF", "refs/heads/main") == "refs/heads/main":
        anbieter(stand.get("anbieter", ""))
