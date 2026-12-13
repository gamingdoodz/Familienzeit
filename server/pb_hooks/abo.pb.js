/// <reference path="../pb_data/types.d.ts" />
// Abo-Links: andere Kalender-Apps abonnieren die Familientermine als ICS-Feed.
// GET  /api/familienzeit/abo                         → { abos: [{ person, url, abgerufen }] } (eigene Links)
// POST /api/familienzeit/abo { person, aktion }      aktion: holen (anlegen, falls neu) | neu (neues Geheimnis) | aus
//      person leer = ganze Familie, sonst eine Person der eigenen Familie → { person, url }
// GET  /abo/{token}.ics                              der Feed, ohne Konto; gilt nur, solange das Konto in der Familie ist.
// Sparsam: Kalender fragen von selbst nur alle paar Stunden; ETag spart die Übertragung, wenn nichts neu ist.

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
  const pRecs = e.app.findRecordsByFilter("persons", "family = {:f}", "", 0, 0, { f: fam })
  const personen = {}
  for (const p of pRecs) personen[p.id] = { id: p.id, name: p.getString("name"), birthday: p.getString("birthday") }
  if (person && !personen[person]) return weg()

  // Vergangenes älter als ein Jahr bleibt draußen (hält den Feed klein), Serien bleiben ganz
  const grenze = lib.zeit(-365 * 24 * 3600 * 1000)
  const recs = e.app.findRecordsByFilter(
    "events",
    "family = {:f} && deleted_at = '' && (end_at >= {:g} || (repeat != '' && (repeat_until = '' || repeat_until >= {:g})))",
    "start_at", 5000, 0, { f: fam, g: grenze },
  )
  const termine = []
  for (const r of recs) {
    let skip = []
    try { skip = JSON.parse(r.getString("skip_dates") || "[]") || [] } catch (_) {}
    const ev = {
      id: r.id, title: r.getString("title"), start_at: r.getString("start_at"), end_at: r.getString("end_at"),
      all_day: r.getBool("all_day"), time_zone: r.getString("time_zone"), persons: r.getStringSlice("persons"),
      brings: r.getString("brings"), picks_up: r.getString("picks_up"), location: r.getString("location"),
      note: r.getString("note"), repeat: r.getString("repeat"), repeat_until: r.getString("repeat_until"),
      skip_dates: Array.isArray(skip) ? skip.map(String) : [], updated: r.getString("updated"),
    }
    if (ics.gehoertZu(ev, person)) termine.push(ev)
  }
  const geburtstage = Object.keys(personen).map((id) => personen[id]).filter((p) => p.birthday && (!person || p.id === person))
  const lage = lib.lage(e.app)
  const name = "FamilienZeit – " + (person ? personen[person].name : familie.getString("name"))
  const text = ics.kalender({
    name, termine, personen, geburtstage,
    ttl: lage === "pause" ? "PT12H" : lage === "sparsam" ? "PT6H" : "PT2H",
    jetzt: Date.now(),
  })

  // Zuletzt abgerufen (höchstens stündlich gespeichert), damit die App zeigen kann, dass das Abo läuft
  const zuletzt = Date.parse(String(abo.getString("abgerufen") || "").replace(" ", "T"))
  if (isNaN(zuletzt) || Date.now() - zuletzt > 3600 * 1000) {
    try { abo.set("abgerufen", lib.zeit()); e.app.saveNoValidate(abo) } catch (_) {}
  }

  // Ohne DTSTAMP gerechnet: gleicher Inhalt = gleicher ETag
  const etag = '"' + $security.sha256(text.replace(/^DTSTAMP:.*$/gm, "")).slice(0, 32) + '"'
  e.response.header().set("ETag", etag)
  e.response.header().set("Cache-Control", "private, max-age=900")
  e.response.header().set("X-Robots-Tag", "noindex")
  if (e.request.header.get("If-None-Match") === etag) return e.noContent(304)
  e.response.header().set("Content-Disposition", 'inline; filename="familienzeit.ics"')
  e.response.header().set("Content-Type", "text/calendar; charset=utf-8") // bleibt, string() setzt nur, wenn leer
  return e.string(200, text)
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
