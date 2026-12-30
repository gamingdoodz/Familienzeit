/// <reference path="../pb_data/types.d.ts" />
// Ende-zu-Ende-Verschlüsselung pro Familie. Der Server kennt keinen Schlüssel und kann nichts entschlüsseln.
// Er sorgt nur für die Regeln:
// - Start erst, wenn alle Mitglieder die neue App haben (öffentlicher Schlüssel am Konto), und nur einmal.
// - Danach nimmt er geschützte Felder nur noch verschlüsselt an (423 = „erst neu abgleichen, dann verschlüsselt senden“).
// - Stufe 2 (lib.stufePruefen): startet von selbst, wenn alle eine App haben, die das kann. Dann kommen auch Personen,
//   Fälligkeiten und „wer hat eingetragen“ verschlüsselt.
// - Eingepackte Schlüssel gehören zur Familie; wer die Familie verlässt, verliert seine, und die Familie bekommt
//   einen neuen Schlüssel (tresor/wechsel).

// ---------- Verschlüsselung starten: POST /api/familienzeit/tresor/start {id} → {id} ----------
// id ist die Kennung des Familienschlüssels, den das Handy gerade erzeugt hat. War ein anderes Handy schneller,
// kommt dessen Kennung zurück, und das Handy wartet auf seinen Schlüssel.
routerAdd("POST", "/api/familienzeit/tresor/start", (e) => {
  const fam = e.auth.getString("family")
  if (!fam) throw new BadRequestError("Keine Familie.")
  if (e.auth.getString("role") === "kind") throw new ForbiddenError("Kinder starten das nicht.")
  const id = String((e.requestInfo().body || {}).id || "")
  if (!/^[0-9a-f]{16}$/.test(id)) throw new BadRequestError("Kennung ungültig.")
  let ergebnis = id
  e.app.runInTransaction((tx) => {
    const f = tx.findRecordById("families", fam)
    if (f.getString("schluessel")) { ergebnis = f.getString("schluessel"); return }
    const ohne = tx.findRecordsByFilter("users", "family = {:f} && pub = ''", "", 1, 0, { f: fam })
    if (ohne.length) throw new ApiError(409, "Noch nicht alle haben die neue App.")
    f.set("schluessel", id)
    tx.save(f)
  })
  e.response.header().set("Cache-Control", "no-store")
  return e.json(200, { id: ergebnis })
}, $apis.requireAuth("users"))

// ---------- Schlüssel wechseln: POST /api/familienzeit/tresor/wechsel {alt, neu} → {id} ----------
// Nach dem Weggang eines Mitglieds (families.wechsel). Das erste Handy mit dem bisherigen Schlüssel erzeugt einen neuen;
// alle eingepackten Schlüssel der Familie fallen weg, das Handy gibt den neuen gleich an alle Mitglieder weiter.
// War ein anderes Handy schneller, kommt dessen Kennung zurück.
routerAdd("POST", "/api/familienzeit/tresor/wechsel", (e) => {
  const fam = e.auth.getString("family")
  if (!fam) throw new BadRequestError("Keine Familie.")
  if (e.auth.getString("role") === "kind") throw new ForbiddenError("Kinder wechseln den Schlüssel nicht.")
  const body = e.requestInfo().body || {}
  const alt = String(body.alt || "")
  const neu = String(body.neu || "")
  if (!/^[0-9a-f]{16}$/.test(alt) || !/^[0-9a-f]{16}$/.test(neu)) throw new BadRequestError("Kennung ungültig.")
  let ergebnis = neu
  e.app.runInTransaction((tx) => {
    const f = tx.findRecordById("families", fam)
    if (f.getString("schluessel") !== alt || !f.getBool("wechsel")) { ergebnis = f.getString("schluessel"); return }
    f.set("schluessel", neu)
    f.set("wechsel", false)
    tx.save(f)
    for (const r of tx.findRecordsByFilter("schluessel", "family = {:f}", "", 0, 0, { f: fam })) tx.delete(r)
  })
  e.response.header().set("Cache-Control", "no-store")
  return e.json(200, { id: ergebnis })
}, $apis.requireAuth("users"))

// ---------- Eingepackte Schlüssel: nur für Mitglieder der eigenen Familie, von wem setzt der Server ----------
onRecordCreateRequest((e) => {
  const uid = e.record.getString("user")
  let u = null
  try { u = e.app.findRecordById("users", uid) } catch (_) {}
  if (!u || u.getString("family") !== e.record.getString("family")) throw new BadRequestError("Konto gehört nicht zu dieser Familie.")
  e.record.set("von", e.auth ? e.auth.id : "")
  e.next()
}, "schluessel")

// Familie verlassen oder entfernt: eingepackte Schlüssel weg, Schlüsselwechsel vormerken
onRecordAfterUpdateSuccess((e) => {
  const alt = e.record.original().getString("family")
  if (alt && alt !== e.record.getString("family")) {
    try {
      for (const r of e.app.findRecordsByFilter("schluessel", "user = {:u}", "", 0, 0, { u: e.record.id })) e.app.delete(r)
    } catch (err) {
      console.log("Schlüssel aufräumen:", err)
    }
    require(`${__hooks}/lib.js`).wechselVormerken(e.app, alt)
  }
  e.next()
}, "users")

// Konto gelöscht: Familie (falls es sie noch gibt) wechselt den Schlüssel
onRecordAfterDeleteSuccess((e) => {
  require(`${__hooks}/lib.js`).wechselVormerken(e.app, e.record.getString("family"))
  e.next()
}, "users")

// ---------- Verschlüsselte Familie: geschützte Felder nur verschlüsselt ----------
// (Stufe 2, lib.stufe2Speichern, ruft familie.pb.js auf: die Reihenfolge der Hook-Dateien ist nicht fest.)
onRecordCreateRequest((e) => {
  require(`${__hooks}/lib.js`).geheimPruefen(e)
  e.next()
}, "events", "templates", "persons", "shopping", "tasks", "meals", "infos", "notes")

onRecordUpdateRequest((e) => {
  require(`${__hooks}/lib.js`).geheimPruefen(e)
  e.next()
}, "events", "templates", "persons", "shopping", "tasks", "meals", "infos", "notes")
