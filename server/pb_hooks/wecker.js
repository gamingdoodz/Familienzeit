// Hilfen für Sofort-Hinweise (wird mit require geladen, ist selbst kein Hook). Siehe wecker.pb.js.

const VOR = "fz_wecker:"
const ABSTAND_MS = 5000 // höchstens ein Signal je Familie in 5 Sekunden, der Rest kommt mit dem nächsten

// Nur öffentliche https-Adressen (kein localhost, keine IP, keine internen Namen)
function adresseOk(url) {
  if (url.length > 1000) return false
  if ($os.getenv("FZ_WECKER_TEST") === "1" && /^http:\/\/127\.0\.0\.1:[0-9]+\//.test(url)) return true // nur im Test-Workflow
  const m = /^https:\/\/([a-z0-9.-]+)(:[0-9]{1,5})?(\/[^\s]*)?$/i.exec(url)
  if (!m) return false
  const host = m[1].toLowerCase()
  if (host.indexOf(".") < 0 || host.endsWith(".")) return false
  if (/^[0-9.]+$/.test(host)) return false
  if (/(^|\.)(localhost|local|internal|lan|home|arpa|invalid|test)$/.test(host)) return false
  return true
}

function vormerken(app, fam, eintrag) {
  const s = app.store()
  let liste = []
  try { liste = JSON.parse(s.get(VOR + fam) || "[]") } catch (_) {}
  liste.push(eintrag)
  s.set(VOR + fam, JSON.stringify(liste.slice(-100)))
}

function nachAenderung(e) {
  try {
    const r = e.record
    if (r.getBool("umgestellt")) return // nur verschlüsselt, inhaltlich nichts Neues
    const fam = r.getString("family")
    const von = r.getString("updated_by") || (e.auth ? e.auth.id : "")
    if (!fam) return
    vormerken(e.app, fam, { von, sicht: r.getString("sicht"), sicht_von: r.getString("sicht_von"), ohne: r.getStringSlice("sicht_ohne") })
    if (!e.app.isTransactional()) wecken(e.app, fam)
  } catch (err) {
    console.log("Wecker vormerken:", err)
  }
}

function alleWecken(app) {
  const alle = app.store().getAll()
  for (const k of Object.keys(alle)) {
    if (k.indexOf(VOR) === 0) wecken(app, k.substring(VOR.length))
  }
}

function sieht(eintrag, konto, kontoVon) {
  if (eintrag.von === konto) return false
  if (!eintrag.sicht) return true
  if (eintrag.sicht === "ich") return eintrag.sicht_von === konto
  if (eintrag.sicht === "ohne") return (eintrag.ohne || []).every((p) => kontoVon(p) !== konto)
  return false
}

function wecken(app, fam) {
  const s = app.store()
  const zeitKey = "fz_wecker_zeit:" + fam
  const zuletzt = s.get(zeitKey) || 0
  if (Date.now() - zuletzt < ABSTAND_MS) return // bleibt vorgemerkt, der Cron holt es nach
  let liste = []
  try { liste = JSON.parse(s.get(VOR + fam) || "[]") } catch (_) {}
  s.remove(VOR + fam)
  if (!liste.length) return
  s.set(zeitKey, Date.now())
  const lib = require(`${__hooks}/lib.js`)
  if (lib.lage(app) === "pause") return
  let konten = null
  const kontoVon = (pid) => {
    if (!konten) {
      konten = {}
      for (const p of app.findRecordsByFilter("persons", "family = {:f}", "", 0, 0, { f: fam })) konten[p.id] = p.getString("user")
    }
    return konten[pid] || ""
  }
  let mitglieder = []
  try { mitglieder = app.findRecordsByFilter("users", "family = {:f} && bildschirm != true", "", 0, 0, { f: fam }) } catch (_) {}
  const gesendet = {}
  for (const u of mitglieder) {
    if (!liste.some((x) => sieht(x, u.id, kontoVon))) continue
    let w = null
    try { w = app.findFirstRecordByFilter("wecker", "user = {:u}", { u: u.id }) } catch (_) {}
    if (!w) continue
    const url = w.getString("endpoint")
    if (gesendet[url]) continue
    gesendet[url] = true
    senden(app, w, url)
  }
}

function senden(app, w, url) {
  try {
    const res = $http.send({
      url,
      method: "POST",
      body: "1",
      headers: { "Content-Type": "text/plain", "TTL": "3600", "Urgency": "high" },
      timeout: 5,
    })
    // Adresse gibt es nicht mehr (App deinstalliert, ntfy abgemeldet): vergessen
    if (res.statusCode === 404 || res.statusCode === 410) app.delete(w)
  } catch (err) {
    console.log("Wecker senden:", String(err).substring(0, 200))
  }
}

module.exports = { adresseOk, nachAenderung, alleWecken, wecken, sieht }
