// Lieferung: der Workflow „Lieferung“ bringt neuen Server-Code, die APK und die ladbaren Pakete hierher.
// So muss niemand etwas bei GitHub abholen, das Repository darf öffentlich oder privat sein.
// (wird mit require geladen, ist selbst kein Hook)
const MB = 1024 * 1024
const GITHUB = "https://github.com/gamingdoodz/familienzeit/releases/download/"

// ersatz: solange die Datei noch nicht geliefert wurde, dorthin weiterleiten (geht nur bei öffentlichem Repository)
const DATEIEN = {
  "FamilienZeit.apk": { max: 400 * MB, typ: "application/vnd.android.package-archive", ersatz: GITHUB + "test/FamilienZeit.apk" },
  "vosk-model-small-de-0.15.zip": { max: 80 * MB, typ: "application/zip", ersatz: GITHUB + "sprachmodell-de/vosk-model-small-de-0.15.zip" },
  "texterkennung-de.zip": { max: 40 * MB, typ: "application/zip", ersatz: GITHUB + "texterkennung-de/texterkennung-de.zip" },
  // Server-Code: nie abrufbar. aktualisieren.sh prüft die Unterschrift und spielt ihn ein.
  "server.tar.gz": { max: 40 * MB, intern: true },
}
const TEIL = 4 * MB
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
  TEIL,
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

  teil(e, name, nr) {
    const d = DATEIEN[name]
    if (!d || !/^\d{1,3}$/.test(nr) || Number(nr) * TEIL >= d.max) throw new BadRequestError("Unbekannte Datei.")
    if (e.request.contentLength > TEIL) throw new ApiError(413, "Das Stück ist zu groß.")
    if (require(`${__hooks}/schutz.js`).platz(e.app) !== "ok" && !d.intern) throw new ApiError(507, "Zu wenig Platz auf dem Server.")
    $os.mkdirAll(eingang(e.app), 0o750)
    $os.writeFile(`${eingang(e.app)}/${name}.teil${Number(nr)}`, toBytes(e.request.body, TEIL), 0o640)
  },

  // Stücke zusammensetzen, Prüfsumme vergleichen, erst dann an die richtige Stelle legen
  fertig(e, name, info) {
    const d = DATEIEN[name]
    const teile = Number(info.teile)
    if (!d || !(teile > 0) || teile * TEIL >= d.max + TEIL || !/^[0-9a-f]{64}$/.test(info.sha256 || "")) throw new BadRequestError("Unvollständige Angaben.")
    const ein = eingang(e.app)
    const neu = `${ein}/${name}.neu`
    // $1 = Datei ohne Endung, $2 = Zahl der Stücke; Stücke gleich löschen, das spart Platz
    const skript = 'set -e; : > "$1.neu"; i=0; while [ $i -lt $2 ]; do cat "$1.teil$i" >> "$1.neu"; rm -f "$1.teil$i"; i=$((i+1)); done; rm -f "$1".teil*; sha256sum "$1.neu"'
    let summe = ""
    try { summe = toString($os.cmd("sh", "-c", skript, "sh", `${ein}/${name}`, String(teile)).output()).slice(0, 64) } catch (_) {}
    if (summe !== info.sha256) {
      try { $os.remove(neu) } catch (_) {}
      throw new BadRequestError("Die Datei kam unvollständig an.")
    }
    if (d.intern) {
      $os.writeFile(`${ein}/${name}.unterschrift`, String(info.unterschrift || ""), 0o640)
      $os.rename(neu, `${ein}/${name}`)
      return
    }
    const alle = stand(e.app)
    alle[name] = { sha256: summe, groesse: da(neu).size(), build: Number(info.build || 0) }
    $os.mkdirAll(ordner(e.app), 0o750)
    $os.rename(neu, `${ordner(e.app)}/${name}`)
    $os.writeFile(`${ordner(e.app)}/stand.json.neu`, JSON.stringify(alle), 0o640)
    $os.rename(`${ordner(e.app)}/stand.json.neu`, `${ordner(e.app)}/stand.json`)
  },
}
