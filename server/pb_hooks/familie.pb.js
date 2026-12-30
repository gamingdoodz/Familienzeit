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
    const umgestellt = lib.nurUmstellung(e) || lib.nurAufgeraeumt(e)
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

// Einkaufsliste, Aufgaben, Haken, Zettel …: wer etwas eingetragen hat, setzt der Server
onRecordCreateRequest((e) => {
  e.record.set("created_by", e.auth ? e.auth.id : "")
  require(`${__hooks}/lib.js`).stufe2Speichern(e, true)
  e.next()
}, "shopping", "tasks", "task_log", "meals", "infos", "notes")

onRecordUpdateRequest((e) => {
  e.record.set("created_by", e.record.original().getString("created_by"))
  require(`${__hooks}/lib.js`).stufe2Speichern(e, false)
  e.next()
}, "shopping", "tasks", "task_log", "meals", "infos", "notes")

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

// Personen: Welches Konto zu welcher Person gehört, legt nur der Server fest (beim Beitreten und Verlassen). Sonst könnte
// sich jemand mit einer anderen Person verknüpfen (oder von der eigenen lösen) und „Wer sieht das?“ umgehen.
onRecordCreateRequest((e) => {
  e.record.set("user", "")
  e.next()
}, "persons")

onRecordUpdateRequest((e) => {
  e.record.set("user", e.record.original().getString("user"))
  e.next()
}, "persons")

// Aus demselben Grund löscht niemand die Person eines Mitglieds (die App bietet es auch nicht an)
onRecordDeleteRequest((e) => {
  if (e.record.getString("user")) throw new BadRequestError("Diese Person gehört zu einem Mitglied.")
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
}, "persons", "events", "templates", "shopping", "tasks", "task_log", "meals", "infos", "notes")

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
// → { family } wenn die Person gleich drin ist, sonst { family: "", wartet: true }: Der Ersteller muss erst zustimmen.
// Ältere Apps schicken kein wartet:true und zeigen nur Fehlertexte, sie bekommen dieselbe Auskunft darum als Fehler.
routerAdd("POST", "/api/familienzeit/beitreten", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const body = e.requestInfo().body || {}
  const code = String(body.code || "").toUpperCase().replace(/[^A-Z0-9]/g, "")
  if (code.length !== 8) throw new BadRequestError("Code ungültig.")
  const schutz = require(`${__hooks}/schutz.js`)
  schutz.codePruefen(e)
  const wartet = (fam) => {
    if (body.wartet === true) return e.json(200, { family: "", wartet: true })
    const f = e.app.findRecordById("families", fam)
    const wer = e.app.findRecordById("users", f.getString("owner")).getString("name") || "Wer die Familie gegründet hat"
    throw new ApiError(409, `Deine Anfrage ist da. ${wer} muss dich noch bestätigen. Tippe danach noch einmal auf Beitreten.`)
  }
  // Denselben Code noch einmal: wartet noch oder ist inzwischen drin
  let eigene = null
  try { eigene = e.app.findFirstRecordByFilter("invites", "code = {:c} && used_by = {:u}", { c: code, u: e.auth.id }) } catch (_) {}
  if (eigene) {
    if (e.auth.getString("family") === eigene.getString("family")) return e.json(200, { family: eigene.getString("family") })
    const b = lib.beitrittVon(e.app, e.auth.id)
    if (b && b.getString("family") === eigene.getString("family")) return wartet(b.getString("family"))
  }
  if (e.auth.getString("family")) throw new BadRequestError("Du bist schon in einer Familie.")
  let famId = ""
  let warten = false
  e.app.runInTransaction((tx) => {
    let inv = null
    try {
      inv = tx.findFirstRecordByFilter("invites", "code = {:c} && used_at = '' && expires > {:j}", { c: code, j: lib.zeit() })
    } catch (_) {}
    if (!inv) {
      schutz.codeFalsch(e, code)
      throw new BadRequestError("Code ungültig oder abgelaufen.")
    }
    famId = inv.getString("family")
    if (lib.istGesperrt(tx, famId, e.auth.id)) {
      throw new ForbiddenError("Du bist in dieser Familie gesperrt. Nur wer sie gegründet hat, kann dich wieder entsperren.")
    }
    warten = lib.beitrittBestaetigen(tx, famId)
    // Niemand soll den Ersteller zumüllen: höchstens 10 offene Anfragen (die Einladung bleibt gültig)
    if (warten && lib.beitritte(tx, famId).filter((b) => b.user !== e.auth.id).length >= 10) {
      throw new BadRequestError("Gerade warten schon viele auf Bestätigung. Bitte später noch mal versuchen.")
    }
    inv.set("used_at", lib.zeit())
    inv.set("used_by", e.auth.id)
    tx.save(inv)
    if (warten) {
      const alt = lib.beitrittVon(tx, e.auth.id)
      if (alt) tx.delete(alt)
      const b = new Record(tx.findCollectionByNameOrId("beitritte"))
      b.set("family", famId)
      b.set("user", e.auth.id)
      b.set("role", inv.getString("role"))
      tx.save(b)
      return
    }
    const u = tx.findRecordById("users", e.auth.id)
    u.set("family", famId)
    u.set("role", inv.getString("role"))
    tx.save(u)
  })
  return warten ? wartet(famId) : e.json(200, { family: famId })
}, $apis.requireAuth("users"))

// ---------- Mitglieder verwalten (nur Ersteller) ----------
// Wie lange vergangene Termine bleiben (Jahre, 0 = alles): gilt für die ganze Familie, stellen nur Erwachsene ein.
// Das Aufräumen selbst machen die Handys beim Abgleich, der Server kann die Zeiten nicht lesen.
routerAdd("POST", "/api/familienzeit/behalten", (e) => {
  const fam = e.auth.getString("family")
  if (!fam || e.auth.getBool("bildschirm") || ["ersteller", "erwachsener"].indexOf(e.auth.getString("role")) < 0) {
    throw new ForbiddenError("Nur Erwachsene der Familie.")
  }
  const jahre = (e.requestInfo().body || {}).jahre
  if ([0, 1, 2, 5].indexOf(jahre) < 0) throw new BadRequestError("Diese Dauer gibt es nicht.")
  const f = e.app.findRecordById("families", fam)
  f.set("behalten", jahre)
  e.app.save(f)
  return e.json(200, { behalten: jahre })
}, $apis.requireAuth("users"))

// { user, aktion: "entfernen" } | { user, aktion: "rolle", role: "erwachsener"|"kind" }
// { user, aktion: "sperren" } | { user, aktion: "entsperren" } → { zurueck } (siehe lib.sperren)
// { user, aktion: "bestaetigen" } → { dabei } | { user, aktion: "ablehnen" }: wer nach einer Einladung wartet
routerAdd("POST", "/api/familienzeit/mitglied", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const body = e.requestInfo().body || {}
  const me = e.auth
  if (me.getString("role") !== "ersteller" || !me.getString("family")) throw new ForbiddenError("Nur der Ersteller.")
  const uid = String(body.user || "")
  if (!uid || uid === me.id) throw new BadRequestError("Ungültiges Mitglied.")
  if (body.aktion === "entsperren") {
    const s = lib.sperreVon(e.app, me.getString("family"), uid)
    if (!s || s.getString("wegen")) throw new NotFoundError("Diese Person ist nicht gesperrt.")
    return e.json(200, { ok: true, zurueck: lib.entsperren(e.app, s) })
  }
  if (body.aktion === "bestaetigen" || body.aktion === "ablehnen") {
    let dabei = false
    e.app.runInTransaction((tx) => {
      const b = lib.beitrittVon(tx, uid)
      if (!b || b.getString("family") !== me.getString("family")) throw new NotFoundError("Diese Anfrage gibt es nicht mehr.")
      const neu = tx.findRecordById("users", uid)
      tx.delete(b)
      if (body.aktion === "bestaetigen" && !neu.getString("family")) {
        neu.set("family", b.getString("family"))
        neu.set("role", b.getString("role"))
        tx.save(neu)
        dabei = true
      }
    })
    return e.json(200, { ok: true, dabei: dabei })
  }
  let u = null
  try { u = e.app.findRecordById("users", uid) } catch (_) {}
  if (!u || u.getString("family") !== me.getString("family")) throw new NotFoundError("Mitglied nicht gefunden.")
  if (body.aktion === "sperren") {
    if (u.getBool("bildschirm")) throw new BadRequestError("Bildschirme werden getrennt, nicht gesperrt.")
    lib.sperren(e.app, u)
    return e.json(200, { ok: true })
  }
  if (body.aktion === "entfernen" && u.getBool("bildschirm")) {
    e.app.delete(u) // Bildschirm entfernen = trennen
    return e.json(200, { ok: true })
  } else if (body.aktion === "entfernen") {
    // Von dieser Person verbundene Bildschirme gehen mit, sonst läse sie im Browser weiter mit
    for (const b of e.app.findRecordsByFilter("users", "family = {:f} && bildschirm = true && gekoppelt_von = {:u}", "", 0, 0, { f: me.getString("family"), u: uid })) e.app.delete(b)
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

// ---------- Gesperrte der Familie (nur Ersteller) ----------
// → { sperren: [{ user, name, role, person, seit, bildschirme }] }
routerAdd("GET", "/api/familienzeit/sperren", (e) => {
  const fam = e.auth.getString("family")
  if (!fam || e.auth.getString("role") !== "ersteller") throw new ForbiddenError("Nur der Ersteller.")
  const alle = e.app.findRecordsByFilter("sperren", "family = {:f}", "created", 0, 0, { f: fam })
  e.response.header().set("Cache-Control", "no-store")
  return e.json(200, {
    sperren: alle.filter((s) => !s.getString("wegen")).map((s) => ({
      user: s.getString("user"),
      name: e.app.findRecordById("users", s.getString("user")).getString("name"),
      role: s.getString("role"),
      person: s.getString("person"),
      seit: s.getString("created"),
      bildschirme: alle.filter((b) => b.getString("wegen") === s.getString("user")).length,
    })),
  })
}, $apis.requireAuth("users"))

// ---------- Wer auf die Bestätigung wartet (nur Ersteller) ----------
// → { beitritte: [{ user, name, role, seit }] } (kommt auch mit jedem Abgleich)
routerAdd("GET", "/api/familienzeit/beitritte", (e) => {
  const fam = e.auth.getString("family")
  if (!fam || e.auth.getString("role") !== "ersteller") throw new ForbiddenError("Nur der Ersteller.")
  e.response.header().set("Cache-Control", "no-store")
  return e.json(200, { beitritte: require(`${__hooks}/lib.js`).beitritte(e.app, fam) })
}, $apis.requireAuth("users"))

// Gesperrte (und Wartende) erfahren es über ihr eigenes Konto: gesperrt = Kennung der Familie. Ohne Familie sieht nur das Konto selbst sich.
onRecordEnrich((e) => {
  if (!e.record.getString("family")) {
    const s = e.app.findRecordsByFilter("sperren", "user = {:u}", "-created", 1, 0, { u: e.record.id })
    if (s.length) {
      e.record.withCustomData(true)
      e.record.set("gesperrt", s[0].getString("family"))
    }
    // Wartet auf den Ersteller: Kennung und Name der Familie (den Namen zeigte schon die Einladung)
    const b = require(`${__hooks}/lib.js`).beitrittVon(e.app, e.record.id)
    if (b) {
      e.record.withCustomData(true)
      e.record.set("wartet", b.getString("family"))
      e.record.set("wartet_name", e.app.findRecordById("families", b.getString("family")).getString("name"))
    }
  }
  e.next()
}, "users")

// Konto eines Gesperrten gelöscht: seine mitgesperrten Bildschirme auch
onRecordAfterDeleteSuccess((e) => {
  for (const s of e.app.findRecordsByFilter("sperren", "wegen = {:u}", "", 0, 0, { u: e.record.id })) {
    try { e.app.delete(e.app.findRecordById("users", s.getString("user"))) } catch (err) { console.log("Bildschirm des Gesperrten:", err) }
  }
  e.next()
}, "users")

// ---------- Familie selbst verlassen (nicht der Ersteller) oder die eigene Anfrage zurückziehen ----------
routerAdd("POST", "/api/familienzeit/verlassen", (e) => {
  const u = e.app.findRecordById("users", e.auth.id)
  if (u.getString("role") === "ersteller") throw new BadRequestError("Der Ersteller kann die Familie nur löschen.")
  if (u.getBool("bildschirm")) throw new BadRequestError("Bildschirme werden getrennt, nicht verlassen.")
  const b = require(`${__hooks}/lib.js`).beitrittVon(e.app, u.id)
  if (b) e.app.delete(b)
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
  loeschen("beitritte", `created < '${lib.zeit(-7 * tag)}'`) // nie beantwortete Anfragen
  // Einkaufsliste: Abgehaktes bleibt 30 Tage (zum schnellen Wieder-Eintragen), dann weg
  loeschen("shopping", `done = true && updated < '${lib.zeit(-30 * tag)}'`)
  // Haken älter als ein Jahr braucht niemand mehr (Sterne zählen nur die Woche)
  loeschen("task_log", `created < '${lib.zeit(-400 * tag)}'`)
  // Essensplan: nach gut einem Jahr weg (Lieblingsgerichte bleiben, solange sie gekocht werden)
  // (Tag verschlüsselt: dann zählt die letzte Änderung)
  loeschen("meals", `day != '' && day < '${lib.zeit(-400 * tag).slice(0, 10)}'`)
  loeschen("meals", `day = '' && updated < '${lib.zeit(-400 * tag)}'`)
  // Zettel: abgelaufene nehmen die Handys selbst ab. Was liegen bleibt (alle Handys aus), geht hier weg:
  // lesbares Datum vorbei, sonst 30 Tage nach der letzten Änderung (länger als 2 Wochen hängt keiner)
  loeschen("notes", `bis != '' && bis < '${lib.zeit(-3 * tag).slice(0, 10)}'`)
  loeschen("notes", `updated < '${lib.zeit(-30 * tag)}'`)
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
    if (famNeu && famAlt !== famNeu) {
      lib.personFuerMitglied(e.app, u)
      const b = lib.beitrittVon(e.app, u.id) // selbst gegründet oder woanders dabei: alte Anfrage weg
      if (b) e.app.delete(b)
    }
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
