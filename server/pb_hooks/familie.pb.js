/// <reference path="../pb_data/types.d.ts" />
// Familie, Rollen, Einladungen und Konto löschen. Alles, was die App nicht selbst setzen darf.

// ---------- Familie gründen: Gründer wird Ersteller ----------
onRecordCreateRequest((e) => {
  if (!e.auth || e.auth.collection().name !== "users") throw new ForbiddenError("Nur angemeldete Nutzer.")
  e.record.set("owner", e.auth.id)
  e.next()
  const u = e.app.findRecordById("users", e.auth.id)
  u.set("family", e.record.id)
  u.set("role", "ersteller")
  e.app.save(u)
}, "families")

// Familie weg (gelöscht oder mit dem Konto des Erstellers): Mitglieder lösen
onRecordAfterDeleteSuccess((e) => {
  const reste = e.app.findRecordsByFilter("users", "family = '' && role != ''", "", 0, 0)
  for (const u of reste) {
    u.set("role", "")
    e.app.save(u)
  }
  e.next()
}, "families")

// ---------- Konto löschen: Ersteller nimmt seine Familie mit ----------
onRecordDelete((e) => {
  const famId = e.record.getString("family")
  if (famId) {
    let fam = null
    try { fam = e.app.findRecordById("families", famId) } catch (_) {}
    if (fam && fam.getString("owner") === e.record.id) e.app.delete(fam)
  }
  e.next()
}, "users")

// ---------- Termine und Vorlagen: Personen prüfen, wer hat angelegt/geändert ----------
onRecordCreateRequest((e) => {
  const lib = require(`${__hooks}/lib.js`)
  lib.pruefePersonen(e.app, e.record)
  if (e.record.collection().name === "events" && e.auth) {
    e.record.set("created_by", e.auth.id)
    e.record.set("updated_by", e.auth.id)
  }
  // Papierkorb: die 30 Tage zählen ab Serverzeit (falsch gestellte Handyuhren löschen nichts zu früh)
  if (e.record.collection().name === "events" && e.record.getString("deleted_at")) e.record.set("deleted_at", lib.zeit())
  if (e.record.collection().name === "events") lib.sichtSetzen(e.app, e, true)
  lib.stufe2Speichern(e, true)
  e.next()
}, "events", "templates")

onRecordUpdateRequest((e) => {
  const lib = require(`${__hooks}/lib.js`)
  lib.pruefePersonen(e.app, e.record)
  if (e.record.collection().name === "events" && e.auth) {
    e.record.set("created_by", e.record.original().getString("created_by"))
    const umgestellt = lib.nurUmstellung(e)
    e.record.set("updated_by", umgestellt ? e.record.original().getString("updated_by") : e.auth.id)
    e.record.set("umgestellt", umgestellt)
  }
  if (e.record.collection().name === "events") {
    const vorher = e.record.original().getString("deleted_at")
    const jetzt = e.record.getString("deleted_at")
    if (jetzt && !vorher) e.record.set("deleted_at", lib.zeit()) // gerade in den Papierkorb gelegt
    else if (jetzt && vorher) e.record.set("deleted_at", vorher) // liegt schon drin: Frist nicht verschieben
    lib.sichtSetzen(e.app, e, false)
  }
  lib.stufe2Speichern(e, false)
  e.next()
}, "events", "templates")

// Einkaufsliste, Aufgaben und Haken: wer etwas eingetragen hat, setzt der Server
onRecordCreateRequest((e) => {
  e.record.set("created_by", e.auth ? e.auth.id : "")
  require(`${__hooks}/lib.js`).stufe2Speichern(e, true)
  e.next()
}, "shopping", "tasks", "task_log", "meals", "infos")

onRecordUpdateRequest((e) => {
  e.record.set("created_by", e.record.original().getString("created_by"))
  require(`${__hooks}/lib.js`).stufe2Speichern(e, false)
  e.next()
}, "shopping", "tasks", "task_log", "meals", "infos")

// Aufgaben: Personen müssen zur Familie gehören
onRecordCreateRequest((e) => {
  require(`${__hooks}/lib.js`).pruefePersonen(e.app, e.record)
  e.next()
}, "tasks")

onRecordUpdateRequest((e) => {
  require(`${__hooks}/lib.js`).pruefePersonen(e.app, e.record)
  e.next()
}, "tasks")

// Haken: Person aus der Familie, Sterne nimmt der Server von der Aufgabe (niemand schummelt sich Sterne)
onRecordCreateRequest((e) => {
  const fam = e.record.getString("family")
  let t = null
  try { t = e.app.findRecordById("tasks", e.record.getString("task")) } catch (_) {}
  if (!t || t.getString("family") !== fam) throw new BadRequestError("Aufgabe gehört nicht zu dieser Familie.")
  const pid = e.record.getString("person")
  if (pid) {
    let p = null
    try { p = e.app.findRecordById("persons", pid) } catch (_) {}
    if (!p || p.getString("family") !== fam) e.record.set("person", "")
  }
  e.record.set("stars", t.getInt("stars"))
  e.next()
}, "task_log")

// Personen: verknüpftes Konto muss in derselben Familie sein
onRecordCreateRequest((e) => {
  const uid = e.record.getString("user")
  if (uid) {
    let u = null
    try { u = e.app.findRecordById("users", uid) } catch (_) {}
    if (!u || u.getString("family") !== e.record.getString("family")) throw new BadRequestError("Konto gehört nicht zu dieser Familie.")
  }
  e.next()
}, "persons")

onRecordUpdateRequest((e) => {
  const uid = e.record.getString("user")
  if (uid && uid !== e.record.original().getString("user")) {
    let u = null
    try { u = e.app.findRecordById("users", uid) } catch (_) {}
    if (!u || u.getString("family") !== e.record.getString("family")) throw new BadRequestError("Konto gehört nicht zu dieser Familie.")
  }
  e.next()
}, "persons")

// ---------- Löschliste für den Abgleich ----------
onRecordAfterDeleteSuccess((e) => {
  try {
    const fam = e.record.getString("family")
    if (fam) {
      e.app.findRecordById("families", fam) // Familie selbst gelöscht? Dann keine Liste nötig
      const t = new Record(e.app.findCollectionByNameOrId("tombstones"))
      t.set("family", fam)
      t.set("coll", e.record.collection().name)
      t.set("record", e.record.id)
      e.app.save(t)
    }
  } catch (_) {}
  e.next()
}, "persons", "events", "templates", "shopping", "tasks", "task_log", "meals", "infos")

// ---------- Einladungen: Code und 48 Stunden setzt der Server ----------
onRecordCreateRequest((e) => {
  const lib = require(`${__hooks}/lib.js`)
  const fam = e.record.getString("family")
  const offen = e.app.countRecords("invites", $dbx.exp("family = {:f} AND used_at = '' AND expires > {:j}", { f: fam, j: lib.zeit() }))
  if (offen >= 10) throw new BadRequestError("Zu viele offene Einladungen. Bitte alte löschen.")
  e.record.set("code", $security.randomStringWithAlphabet(8, lib.CODE_ZEICHEN))
  e.record.set("expires", lib.zeit(48 * 3600 * 1000))
  e.record.set("used_at", "")
  e.record.set("used_by", "")
  e.record.set("created_by", e.auth.id)
  e.next()
}, "invites")

// ---------- Einladung einlösen ----------
routerAdd("POST", "/api/familienzeit/beitreten", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const body = e.requestInfo().body || {}
  const code = String(body.code || "").toUpperCase().replace(/[^A-Z0-9]/g, "")
  if (code.length !== 8) throw new BadRequestError("Code ungültig.")
  if (e.auth.getString("family")) throw new BadRequestError("Du bist schon in einer Familie.")
  let famId = ""
  e.app.runInTransaction((tx) => {
    let inv = null
    try {
      inv = tx.findFirstRecordByFilter("invites", "code = {:c} && used_at = '' && expires > {:j}", { c: code, j: lib.zeit() })
    } catch (_) {}
    if (!inv) throw new BadRequestError("Code ungültig oder abgelaufen.")
    inv.set("used_at", lib.zeit())
    inv.set("used_by", e.auth.id)
    tx.save(inv)
    const u = tx.findRecordById("users", e.auth.id)
    u.set("family", inv.getString("family"))
    u.set("role", inv.getString("role"))
    tx.save(u)
    famId = inv.getString("family")
  })
  return e.json(200, { family: famId })
}, $apis.requireAuth("users"))

// ---------- Mitglieder verwalten (nur Ersteller) ----------
// { user, aktion: "entfernen" } oder { user, aktion: "rolle", role: "erwachsener"|"kind" }
routerAdd("POST", "/api/familienzeit/mitglied", (e) => {
  const body = e.requestInfo().body || {}
  const me = e.auth
  if (me.getString("role") !== "ersteller" || !me.getString("family")) throw new ForbiddenError("Nur der Ersteller.")
  const uid = String(body.user || "")
  if (!uid || uid === me.id) throw new BadRequestError("Ungültiges Mitglied.")
  let u = null
  try { u = e.app.findRecordById("users", uid) } catch (_) {}
  if (!u || u.getString("family") !== me.getString("family")) throw new NotFoundError("Mitglied nicht gefunden.")
  if (body.aktion === "entfernen" && u.getBool("bildschirm")) {
    e.app.delete(u) // Bildschirm entfernen = trennen
    return e.json(200, { ok: true })
  } else if (body.aktion === "entfernen") {
    u.set("family", "")
    u.set("role", "")
  } else if (body.aktion === "rolle" && (body.role === "erwachsener" || body.role === "kind")) {
    u.set("role", body.role)
  } else {
    throw new BadRequestError("Unbekannte Aktion.")
  }
  e.app.save(u)
  return e.json(200, { ok: true })
}, $apis.requireAuth("users"))

// ---------- Familie selbst verlassen (nicht der Ersteller) ----------
routerAdd("POST", "/api/familienzeit/verlassen", (e) => {
  const u = e.app.findRecordById("users", e.auth.id)
  if (u.getString("role") === "ersteller") throw new BadRequestError("Der Ersteller kann die Familie nur löschen.")
  if (u.getBool("bildschirm")) throw new BadRequestError("Bildschirme werden getrennt, nicht verlassen.")
  u.set("family", "")
  u.set("role", "")
  e.app.save(u)
  return e.json(200, { ok: true })
}, $apis.requireAuth("users"))

// ---------- Lage für die App: frei, sparsam oder pause (App gleicht dann seltener ab) ----------
routerAdd("GET", "/api/familienzeit/lage", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  e.response.header().set("Cache-Control", "max-age=60")
  return e.json(200, { level: lib.lage(e.app), platz: require(`${__hooks}/schutz.js`).platz(e.app) })
})

// ---------- Nachts aufräumen (03:17 UTC, außerhalb des Broker-Fensters) ----------
// Papierkorb: nach 30 Tagen endgültig weg (die Löschliste sagt es den Handys beim nächsten Abgleich).
cronAdd("familienzeit_aufraeumen", "17 3 * * *", () => {
  const lib = require(`${__hooks}/lib.js`)
  const tag = 24 * 3600 * 1000
  const loeschen = (coll, filter) => {
    for (let i = 0; i < 50; i++) { // höchstens 50 × 200 pro Nacht, in kleinen Stücken
      const recs = $app.findRecordsByFilter(coll, filter, "", 200, 0)
      if (!recs.length) break
      for (const r of recs) { try { $app.delete(r) } catch (_) {} }
    }
  }
  loeschen("events", `deleted_at != '' && deleted_at < '${lib.zeit(-30 * tag)}'`)
  loeschen("invites", `expires < '${lib.zeit(-7 * tag)}'`)
  // Einkaufsliste: Abgehaktes bleibt 30 Tage (zum schnellen Wieder-Eintragen), dann weg
  loeschen("shopping", `done = true && updated < '${lib.zeit(-30 * tag)}'`)
  // Haken älter als ein Jahr braucht niemand mehr (Sterne zählen nur die Woche)
  loeschen("task_log", `created < '${lib.zeit(-400 * tag)}'`)
  // Essensplan: nach gut einem Jahr weg (Lieblingsgerichte bleiben, solange sie gekocht werden)
  // (Tag verschlüsselt: dann zählt die letzte Änderung)
  loeschen("meals", `day != '' && day < '${lib.zeit(-400 * tag).slice(0, 10)}'`)
  loeschen("meals", `day = '' && updated < '${lib.zeit(-400 * tag)}'`)
  loeschen("tombstones", `created < '${lib.zeit(-90 * tag)}'`)
  // Gelöschtes und Überschriebenes (z. B. von vor der Verschlüsselung) auch aus der Datenbankdatei entfernen,
  // vor der nächtlichen Sicherung
  try { $app.vacuum() } catch (err) { console.log("Aufräumen der Datei:", err) }
})

// ---------- Mitglieder und ihre Personen im Kalender ----------
// Familie gegründet oder beigetreten: eigene Person anlegen. Verlassen oder entfernt: Person bleibt
// (alte Termine behalten ihre Farbe), ist aber nicht mehr mit dem Konto verknüpft.
// Name geändert: Personenname zieht mit, solange er nicht von Hand anders gesetzt wurde.
onRecordAfterUpdateSuccess((e) => {
  const lib = require(`${__hooks}/lib.js`)
  const u = e.record
  const alt = u.original()
  const famAlt = alt.getString("family")
  const famNeu = u.getString("family")
  try {
    if (famAlt && famAlt !== famNeu) {
      const meine = e.app.findRecordsByFilter("persons", "family = {:f} && user = {:u}", "", 0, 0, { f: famAlt, u: u.id })
      for (const p of meine) {
        p.set("user", "")
        e.app.save(p)
      }
    }
    if (famNeu && famAlt !== famNeu) lib.personFuerMitglied(e.app, u)
    const nameAlt = alt.getString("name")
    const nameNeu = u.getString("name")
    if (famNeu && famAlt === famNeu && nameNeu && nameAlt !== nameNeu) {
      const meine = e.app.findRecordsByFilter("persons", "family = {:f} && user = {:u}", "", 0, 0, { f: famNeu, u: u.id })
      for (const p of meine) {
        if (p.getString("name") === (nameAlt || "Ich").slice(0, 40)) {
          p.set("name", nameNeu.slice(0, 40))
          e.app.save(p)
        }
      }
    }
  } catch (err) {
    console.log("Person zum Mitglied:", err)
  }
  e.next()
}, "users")
