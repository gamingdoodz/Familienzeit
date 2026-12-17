/// <reference path="../pb_data/types.d.ts" />
// Sofort-Hinweise ohne Firebase (siehe pb_migrations/1700000015_wecker.js).
// POST /api/familienzeit/wecker {endpoint}: Adresse des Handys merken ("" = vergessen).
// Termin eingetragen/geändert → die anderen Konten der Familie bekommen ein leeres Wecksignal. Private Termine
// („Wer sieht das?“) wecken nur, wer sie sehen darf. Bildschirme und der Ändernde selbst werden nie geweckt.
// Mehrere Änderungen auf einmal (Batch) ergeben ein Signal. Bei "pause" der Serverabsprache wird nicht geweckt.

routerAdd("POST", "/api/familienzeit/wecker", (e) => {
  const w = require(`${__hooks}/wecker.js`)
  if (e.auth.getBool("bildschirm")) throw new ForbiddenError("Nicht für Bildschirme.")
  const body = e.requestInfo().body || {}
  const endpoint = String(body.endpoint || "").trim()
  let rec = null
  try { rec = e.app.findFirstRecordByFilter("wecker", "user = {:u}", { u: e.auth.id }) } catch (_) {}
  if (!endpoint) {
    if (rec) e.app.delete(rec)
    return e.json(200, { an: false })
  }
  if (!w.adresseOk(endpoint)) throw new BadRequestError("Adresse ungültig.")
  if (!rec) {
    rec = new Record(e.app.findCollectionByNameOrId("wecker"))
    rec.set("user", e.auth.id)
  }
  rec.set("endpoint", endpoint)
  e.app.save(rec)
  return e.json(200, { an: true })
}, $apis.requireAuth("users"))

// Einzelne Änderung (Web-Oberfläche) sofort, im Batch (App) erst nach dem Speichern aller Teile
onRecordCreateRequest((e) => {
  e.next()
  require(`${__hooks}/wecker.js`).nachAenderung(e)
}, "events")

onRecordUpdateRequest((e) => {
  e.next()
  require(`${__hooks}/wecker.js`).nachAenderung(e)
}, "events")

onBatchRequest((e) => {
  e.next()
  require(`${__hooks}/wecker.js`).alleWecken(e.app)
})

// Sicherheitsnetz: was noch vorgemerkt ist (z. B. gerade gesendet), spätestens nach einer Minute
cronAdd("familienzeit_wecker", "* * * * *", () => {
  require(`${__hooks}/wecker.js`).alleWecken($app)
})
