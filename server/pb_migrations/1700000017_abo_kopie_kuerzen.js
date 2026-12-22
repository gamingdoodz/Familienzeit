/// <reference path="../pb_data/types.d.ts" />
// Schon gespeicherte lesbare Abo-Kopien (abos.kopie) auf das kürzen, was der jeweilige Link zeigt.
// Gleiche Regel wie kopieKuerzen in pb_hooks/ics.js (hier ausgeschrieben, Migrationen laden keine Hooks).
// kopie_stand bleibt: die Links laufen ohne neues Hochladen weiter.
migrate((app) => {
  for (const abo of app.findRecordsByFilter("abos", "person != ''", "", 0, 0)) {
    let kopie = null
    try { kopie = JSON.parse(abo.getString("kopie") || "null") } catch (_) {}
    if (!kopie || !kopie.personen) continue
    const person = abo.getString("person")
    const noetig = {}
    noetig[person] = true
    for (const t of kopie.termine || []) for (const id of (t.persons || []).concat([t.brings, t.picks_up])) if (id) noetig[id] = true
    const personen = {}
    for (const id of Object.keys(kopie.personen)) {
      if (!noetig[id]) continue
      const p = kopie.personen[id]
      personen[id] = id === person ? p : { id, name: p.name }
    }
    abo.set("kopie", { personen, termine: kopie.termine || [] })
    app.saveNoValidate(abo)
  }
}, (app) => {})
