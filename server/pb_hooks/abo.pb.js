/// <reference path="../pb_data/types.d.ts" />
// Abo-Links: andere Kalender-Apps abonnieren die Familientermine als ICS-Feed.
// GET  /api/familienzeit/abo                         → { abos: [{ person, url, abgerufen }] } (eigene Links)
// POST /api/familienzeit/abo { person, aktion }      aktion: holen (anlegen, falls neu) | neu (neues Geheimnis) | aus
//      person leer = ganze Familie, sonst eine Person der eigenen Familie → { person, url }
// GET  /abo/{token}.ics                              der Feed, ohne Konto; gilt nur, solange das Konto in der Familie ist.
// Sparsam: Kalender fragen von selbst nur alle paar Stunden; immer die ganze Antwort, kein ETag/304 (siehe abliefern in ics.js).

routerAdd("GET", "/api/familienzeit/abo", (e) => {
  const fam = e.auth.getString("family")
  const ADRESSE = "https://" + e.request.host
  e.response.header().set("Cache-Control", "no-store")
  if (!fam) return e.json(200, { abos: [] })
  const recs = e.app.findRecordsByFilter("abos", "user = {:u} && family = {:f}", "created", 20, 0, { u: e.auth.id, f: fam })
  return e.json(200, {
    abos: recs.map((r) => ({ person: r.getString("person"), url: `${ADRESSE}/abo/${r.getString("token")}.ics`, abgerufen: r.getString("abgerufen") })),
  })
}, $apis.requireAuth("users"))

routerAdd("POST", "/api/familienzeit/abo", (e) => {
  const body = e.requestInfo().body || {}
  const fam = e.auth.getString("family")
  if (!fam) throw new BadRequestError("Erst eine Familie gründen oder beitreten.")
  const person = String(body.person || "")
  if (person) {
    let p = null
    try { p = e.app.findRecordById("persons", person) } catch (_) {}
    if (!p || p.getString("family") !== fam) throw new BadRequestError("Person gehört nicht zu dieser Familie.")
  }
  let rec = null
  try {
    rec = e.app.findFirstRecordByFilter("abos", "user = {:u} && family = {:f} && person = {:p}", { u: e.auth.id, f: fam, p: person })
  } catch (_) {}
  const aktion = String(body.aktion || "holen")
  if (aktion === "aus") {
    if (rec) e.app.delete(rec)
    return e.json(200, { ok: true })
  }
  if (aktion === "kopie") {
    // Verschlüsselte Familie: das Handy legt die lesbare Kopie für diesen Abo-Link ab (nur Termine und Personen,
    // die der Link zeigt). Ohne Abo-Link gibt es keine Kopie.
    if (!rec) throw new NotFoundError("Diesen Abo-Link gibt es nicht.")
    let kopie = null
    try { kopie = JSON.parse(JSON.stringify(body.kopie)) } catch (_) {}
    if (!kopie || typeof kopie !== "object" || !Array.isArray(kopie.termine) || !kopie.personen || typeof kopie.personen !== "object") throw new BadRequestError("Kopie ungültig.")
    if (JSON.stringify(kopie).length > 3500000) throw new BadRequestError("Zu viele Termine für den Abo-Link.")
    rec.set("kopie", require(`${__hooks}/ics.js`).kopieKuerzen(kopie, person))
    rec.set("kopie_stand", String(body.stand || "").slice(0, 64))
    e.app.save(rec)
    return e.json(200, { ok: true })
  }
  if (aktion !== "holen" && aktion !== "neu") throw new BadRequestError("Unbekannte Aktion.")
  if (!rec) {
    if (e.app.countRecords("abos", $dbx.hashExp({ user: e.auth.id })) >= 20) throw new BadRequestError("Zu viele Abo-Links.")
    rec = new Record(e.app.findCollectionByNameOrId("abos"))
    rec.set("family", fam)
    rec.set("user", e.auth.id)
    rec.set("person", person)
  }
  if (!rec.getString("token") || aktion === "neu") {
    rec.set("token", $security.randomStringWithAlphabet(40, "abcdefghijklmnopqrstuvwxyz0123456789"))
    rec.set("abgerufen", "")
  }
  e.app.save(rec)
  return e.json(200, { person, url: `https://${e.request.host}/abo/${rec.getString("token")}.ics` })
}, $apis.requireAuth("users"))

routerAdd("GET", "/abo/{datei}", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const ics = require(`${__hooks}/ics.js`)
  const token = String(e.request.pathValue("datei") || "").replace(/\.ics$/, "")
  const weg = () => e.string(404, "Diesen Kalender gibt es nicht mehr. Bitte in FamilienZeit einen neuen Abo-Link holen.")
  if (!/^[a-z0-9]{32,64}$/.test(token)) return weg()
  let abo = null
  try { abo = e.app.findFirstRecordByFilter("abos", "token = {:t}", { t: token }) } catch (_) {}
  if (!abo) return weg()
  const fam = abo.getString("family")
  // Nur solange das Konto noch in der Familie ist (entfernt oder verlassen: Link gilt nicht mehr)
  let u = null
  try { u = e.app.findRecordById("users", abo.getString("user")) } catch (_) {}
  if (!u || u.getString("family") !== fam) return weg()
  let familie = null
  try { familie = e.app.findRecordById("families", fam) } catch (_) {}
  if (!familie) return weg()

  const person = abo.getString("person")
  const lage = lib.lage(e.app)
  const ttl = lage === "pause" ? "PT12H" : lage === "sparsam" ? "PT6H" : "PT2H"
  let text = ""
  if (familie.getString("schluessel")) {
    // Verschlüsselte Familie: der Server kann nichts lesen, er gibt die Kopie weiter, die das Handy abgelegt hat
    let kopie = null
    try { kopie = JSON.parse(abo.getString("kopie") || "null") } catch (_) {}
    const personen = (kopie && kopie.personen) || {}
    const termine = ((kopie && kopie.termine) || []).filter((ev) => ev && ev.start_at)
    const geburtstage = Object.keys(personen).map((id) => personen[id]).filter((p) => p && p.birthday && (!person || p.id === person))
    const name = "FamilienZeit – " + (person ? ((personen[person] && personen[person].name) || "Person") : familie.getString("name"))
    text = ics.kalender({ name, termine, personen, geburtstage, ttl, jetzt: Date.now(), wartet: !kopie, link: abo.id })
  } else {
    text = ics.feedAusDatenbank(e, lib, fam, person, familie, ttl, abo.id)
    if (text === null) return weg()
  }
  return ics.abliefern(e, lib, abo, text)
})

// Konto verlässt die Familie oder wird entfernt: seine Abo-Links sind weg
onRecordAfterUpdateSuccess((e) => {
  const alt = e.record.original().getString("family")
  if (alt && alt !== e.record.getString("family")) {
    try {
      const recs = e.app.findRecordsByFilter("abos", "user = {:u}", "", 0, 0, { u: e.record.id })
      for (const r of recs) e.app.delete(r)
    } catch (err) {
      console.log("Abo-Links aufräumen:", err)
    }
  }
  e.next()
}, "users")
