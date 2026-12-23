// Lieferung: der Workflow „Lieferung“ sorgt dafür, dass neuer Server-Code, die APK und die ladbaren Pakete hierher kommen.
// Der Server braucht keinen Zugang zu GitHub, das Repository darf öffentlich oder privat sein.
// (wird mit require geladen, ist selbst kein Hook)
const MB = 1024 * 1024
// Nur von dort (Dateien der Releases, die Adresse gilt wenige Minuten und nur für eine Datei)
const QUELLE = /^https:\/\/(release-assets|objects)\.githubusercontent\.com\/\S+$/
const GITHUB = "https://github.com/gamingdoodz/familienzeit/releases/download/"

// ersatz: solange die Datei noch nicht geliefert wurde, dorthin weiterleiten (geht nur bei öffentlichem Repository)
const DATEIEN = {
  "FamilienZeit.apk": { max: 400 * MB, typ: "application/vnd.android.package-archive", ersatz: GITHUB + "test/FamilienZeit.apk" },
  "vosk-model-small-de-0.15.zip": { max: 80 * MB, typ: "application/zip", ersatz: GITHUB + "sprachmodell-de/vosk-model-small-de-0.15.zip" },
  "texterkennung-de.zip": { max: 40 * MB, typ: "application/zip", ersatz: GITHUB + "texterkennung-de/texterkennung-de.zip" },
  // Server-Code: nie abrufbar. aktualisieren.sh prüft die Unterschrift und spielt ihn ein.
  "server.tar.gz": { max: 40 * MB, intern: true },
}
const MINUTEN = 45

const basis = (app) => `${app.dataDir()}/..`
const eingang = (app) => `${basis(app)}/eingang`
const ordner = (app) => `${basis(app)}/laden`

function da(pfad) {
  try { return $os.stat(pfad) } catch (_) { return null }
}
function stand(app) {
  try { return JSON.parse(toString($os.readFile(`${ordner(app)}/stand.json`))) } catch (_) { return {} }
}

module.exports = {
  DATEIEN,
  da,
  stand,
  basis,
  ordner,

  // PocketBase bricht Antworten nach 5 Minuten ab. Große Downloads über langsames Internet dürfen 45 Minuten dauern.
  mehrZeit(e) {
    try {
      let w = e.response
      for (let i = 0; i < 6 && w && !w.setWriteDeadline; i++) w = w.unwrap ? w.unwrap() : null
      if (w) w.setWriteDeadline(new DateTime().add(MINUTEN * 60 * 1e9).time())
      else console.log("Laden: Zeitgrenze nicht änderbar")
    } catch (err) { console.log("Laden: Zeitgrenze nicht änderbar:", err) }
  },

  // Nur der Workflow kennt den Schlüssel, hier liegt nur sein Prüfwert
  darf(e) {
    let soll = ""
    try { soll = toString($os.readFile(`${__hooks}/../aussensicherung/abruf.sha256`)).trim().toLowerCase() } catch (_) {}
    return soll.length === 64 && $security.equal($security.sha256(e.request.header.get("X-Abruf") || ""), soll)
  },

  // „<commit> <Zeitpunkt>“ des laufenden Server-Codes, leer solange er noch aus git kommt
  serverStand() {
    try {
      const t = toString($os.readFile(`${__hooks}/../../LIEFERUNG`)).trim().split(" ")
      return { commit: t[0], zeit: Number(t[1]) }
    } catch (_) { return { commit: "", zeit: 0 } }
  },

  // Der Workflow nennt eine kurz gültige Adresse bei GitHub, der Server lädt die Datei im Hintergrund selbst.
  // Der Workflow fragt mit demselben Aufruf nach, bis „fertig“ kommt. Erst mit richtiger Prüfsumme zählt die Datei.
  holen(e, name, info) {
    const d = DATEIEN[name]
    const summe = String(info.sha256 || "")
    const url = String(info.url || "")
    if (!d || !/^[0-9a-f]{64}$/.test(summe) || !QUELLE.test(url)) throw new BadRequestError("Unvollständige Angaben.")
    const ein = eingang(e.app)
    const datei = `${ein}/${name}.${summe}`
    if (da(datei)) {
      this.ablegen(e, name, summe, info)
      return { fertig: true }
    }
    if (da(`${datei}.fehler`)) {
      const fehler = toString($os.readFile(`${datei}.fehler`)).slice(0, 300)
      $os.remove(`${datei}.fehler`)
      return { fertig: false, fehler }
    }
    const laeuft = da(`${datei}.laeuft`)
    if (laeuft && Date.now() / 1000 - laeuft.modTime().unix() < 120) return { fertig: false, bytes: laeuft.size() }
    if (!d.intern && require(`${__hooks}/schutz.js`).platz(e.app) !== "ok") throw new ApiError(507, "Zu wenig Platz auf dem Server.")
    $os.mkdirAll(ein, 0o750)
    // $1 = Zieldatei, $2 = Adresse, $3 = Prüfsumme, $4 = Größe höchstens, $5 = Name. Läuft weiter, wenn die Anfrage zu Ende ist.
    const skript = `cd "$(dirname "$1")" && find . -name "$5.*" ! -name "*.unterschrift" -mmin +60 -delete
: > "$1.laeuft"
( if curl -fsSL --proto =https --connect-timeout 20 -m 1500 --speed-limit 500 --speed-time 60 --max-filesize "$4" -o "$1.laeuft" "$2" 2> "$1.grund" \\
     && [ "$(sha256sum < "$1.laeuft" | cut -c1-64)" = "$3" ]
  then mv "$1.laeuft" "$1"
  else echo "Laden fehlgeschlagen: $(cut -c1-200 "$1.grund")" > "$1.fehler"; rm -f "$1.laeuft"
  fi; rm -f "$1.grund" ) > /dev/null 2>&1 < /dev/null &`
    $os.cmd("sh", "-c", skript, "sh", datei, url, summe, String(d.max), name).run()
    return { fertig: false, bytes: 0 }
  },

  ablegen(e, name, summe, info) {
    const quelle = `${eingang(e.app)}/${name}.${summe}`
    if (DATEIEN[name].intern) {
      $os.writeFile(`${eingang(e.app)}/${name}.unterschrift`, String(info.unterschrift || ""), 0o640)
      $os.rename(quelle, `${eingang(e.app)}/${name}`)
      return
    }
    const alle = stand(e.app)
    alle[name] = { sha256: summe, groesse: da(quelle).size(), build: Number(info.build || 0) }
    $os.mkdirAll(ordner(e.app), 0o750)
    $os.rename(quelle, `${ordner(e.app)}/${name}`)
    $os.writeFile(`${ordner(e.app)}/stand.json.neu`, JSON.stringify(alle), 0o640)
    $os.rename(`${ordner(e.app)}/stand.json.neu`, `${ordner(e.app)}/stand.json`)
  },
}
