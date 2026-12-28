/// <reference path="../pb_data/types.d.ts" />
// Abo-Links: andere Kalender-Apps abonnieren die Familientermine als ICS-Feed.
//
// Der Server kennt das Geheimnis eines Links nicht (Migration 1700000021): gespeichert sind nur dessen Prüfwert
// (kennung) und die Kopie der Termine, die das Handy mit einem Schlüssel aus dem Geheimnis verschlossen hat (inhalt).
// Erst wenn ein Kalender den Link aufruft, steht das Geheimnis in der Adresse, und die Kopie wird für diese eine Antwort
// im Arbeitsspeicher geöffnet. Rechnung in abogeheimnis.js, gleich in Abo.kt (App).
//
// GET  /api/familienzeit/abo?v=2   → { abos: [...] } eigene Links. Neue: { id, person, link, bis, abgerufen },
//      noch nicht umgestellte: { id, person, url, abgerufen }
// POST /api/familienzeit/abo { aktion, ... }
//      anlegen   { person, kennung, link, inhalt, stand, bis } neuer Link (Geheimnis denkt sich das Handy aus)
//      inhalt    { id, inhalt, stand }          Kopie auffrischen
//      erneuern  { id, kennung, link, inhalt, stand } neues Geheimnis, die alte Adresse gilt nicht mehr
//      umstellen { id, kennung, link, inhalt, stand } bisheriger Link: Adresse bleibt, Geheimnis und lesbare Kopie weg
//      merken    { id, link }                   nach einem Wechsel des Familienschlüssels
//      ablauf    { id, bis }                    bis leer = ohne Ende
//      sperren   { id }
//      Für ältere Apps: { person, aktion: holen | neu | aus | kopie }
// GET  /abo/{geheimnis}.ics        der Feed, ohne Konto; gilt nur, solange das Konto in der Familie ist.
// Sparsam: Kalender fragen von selbst nur alle paar Stunden; immer die ganze Antwort, kein ETag/304 (siehe abliefern in ics.js).

routerAdd("GET", "/api/familienzeit/abo", (e) => {
  const fam = e.auth.getString("family")
  const ADRESSE = "https://" + e.request.host
  e.response.header().set("Cache-Control", "no-store")
  if (!fam) return e.json(200, { abos: [] })
  const neueApp = String(e.request.url.query().get("v") || "") === "2"
  const recs = e.app.findRecordsByFilter("abos", "user = {:u} && family = {:f}", "created", 20, 0, { u: e.auth.id, f: fam })
  return e.json(200, {
    abos: recs.map((r) => {
      const a = { id: r.id, person: r.getString("person"), abgerufen: r.getString("abgerufen") }
      if (r.getString("token")) a.url = `${ADRESSE}/abo/${r.getString("token")}.ics`
      else if (neueApp) { a.link = r.getString("link"); a.bis = r.getString("bis") }
      else a.url = "Bitte FamilienZeit aktualisieren, dann steht der Link wieder hier."
      return a
    }),
  })
}, $apis.requireAuth("users"))

routerAdd("POST", "/api/familienzeit/abo", (e) => {
  const body = e.requestInfo().body || {}
  const fam = e.auth.getString("family")
  if (!fam) throw new BadRequestError("Erst eine Familie gründen oder beitreten.")
  if (e.auth.getBool("bildschirm")) throw new ForbiddenError("Bildschirme haben keine Abo-Links.")
  const g = require(`${__hooks}/abogeheimnis.js`)
  const aktion = String(body.aktion || "holen")
  if (g.AKTIONEN.indexOf(aktion) >= 0) return g.ausfuehren(e, fam, aktion, body)

  // ---------- Ältere Apps ----------
  const person = String(body.person || "")
  if (person) g.personPruefen(e.app, fam, person)
  let rec = null
  try {
    rec = e.app.findFirstRecordByFilter("abos", "user = {:u} && family = {:f} && person = {:p} && token != ''", { u: e.auth.id, f: fam, p: person })
  } catch (_) {}
  if (aktion === "aus") {
    if (rec) e.app.delete(rec)
    return e.json(200, { ok: true })
  }
  if (aktion === "kopie") {
    // Verschlüsselte Familie, ältere App: lesbare Kopie, bis die neue App den Link umstellt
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
  // Hat das Konto schon ein Handy mit der neuen App, entstehen keine lesbaren Links mehr
  if (e.auth.getInt("kann") >= 3 && (!rec || aktion === "neu")) throw new BadRequestError("Bitte FamilienZeit auf diesem Handy aktualisieren, dann geht es wieder.")
  if (!rec) {
    g.platzPruefen(e.app, e.auth.id)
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
  const g = require(`${__hooks}/abogeheimnis.js`)
  const geheimnis = String(e.request.pathValue("datei") || "").replace(/\.ics$/, "")
  const weg = () => e.string(404, "Diesen Kalender gibt es nicht mehr. Bitte in FamilienZeit einen neuen Abo-Link holen.")
  if (!/^[a-z0-9]{32,64}$/.test(geheimnis)) return weg()
  let abo = null
  try { abo = e.app.findFirstRecordByFilter("abos", "kennung = {:k}", { k: g.kennung(geheimnis) }) } catch (_) {}
  if (!abo) try { abo = e.app.findFirstRecordByFilter("abos", "token = {:t}", { t: geheimnis }) } catch (_) {}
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
  const jetzt = Date.now()
  const bis = g.bisMs(abo)
  // Abgelaufen: keine Termine mehr, nur ein Hinweis (ein 404 ließe in vielen Kalendern still den alten Stand stehen)
  if (bis !== null && bis <= jetzt) {
    return ics.abliefern(e, lib, abo, ics.kalender({ name: "FamilienZeit", termine: [], personen: {}, geburtstage: [], ttl, jetzt, abgelaufen: true, link: abo.id }))
  }
  const endet = bis !== null && bis - jetzt < 30 * 24 * 3600 * 1000 ? bis : null
  let text = ""
  if (familie.getString("schluessel")) {
    // Verschlüsselte Familie: der Server kann nichts lesen, erst der Link öffnet die Kopie, die das Handy abgelegt hat
    const kopie = g.kopieOeffnen(abo, geheimnis)
    const personen = (kopie && kopie.personen) || {}
    const termine = ((kopie && kopie.termine) || []).filter((ev) => ev && ev.start_at)
    const geburtstage = Object.keys(personen).map((id) => personen[id]).filter((p) => p && p.birthday && (!person || p.id === person))
    const name = "FamilienZeit – " + (person ? ((personen[person] && personen[person].name) || "Person") : familie.getString("name"))
    text = ics.kalender({ name, termine, personen, geburtstage, ttl, jetzt, wartet: !kopie, endet, link: abo.id })
  } else {
    text = ics.feedAusDatenbank(e, lib, fam, person, familie, ttl, abo.id, endet)
    if (text === null) return weg()
  }
  return ics.abliefern(e, lib, abo, text)
})

// Nachts: Kopien abgelaufener Links weg (nach dem Verlängern legt das Handy eine neue ab)
cronAdd("familienzeit_abos", "11 3 * * *", () => {
  const lib = require(`${__hooks}/lib.js`)
  for (const r of $app.findRecordsByFilter("abos", "bis != '' && bis < {:j} && inhalt != ''", "", 500, 0, { j: lib.zeit() })) {
    r.set("inhalt", "")
    r.set("kopie_stand", "")
    try { $app.save(r) } catch (err) { console.log("Abo-Kopie aufräumen:", err) }
  }
})

// Konto verlässt die Familie oder wird entfernt: seine Abo-Links sind weg. Gesperrt: Die Links ruhen (der Feed oben
// liefert nichts, solange das Konto nicht in der Familie ist), nur die Termine darin sind weg. Nach dem Entsperren legt das Handy sie neu ab.
onRecordAfterUpdateSuccess((e) => {
  const alt = e.record.original().getString("family")
  if (alt && alt !== e.record.getString("family")) {
    try {
      const ruht = !!require(`${__hooks}/lib.js`).sperreVon(e.app, alt, e.record.id)
      const recs = e.app.findRecordsByFilter("abos", "user = {:u} && family = {:f}", "", 0, 0, { u: e.record.id, f: alt })
      for (const r of recs) {
        if (!ruht) { e.app.delete(r); continue }
        r.set("inhalt", "")
        r.set("kopie", null)
        r.set("kopie_stand", "")
        e.app.save(r)
      }
    } catch (err) {
      console.log("Abo-Links aufräumen:", err)
    }
  }
  e.next()
}, "users")
