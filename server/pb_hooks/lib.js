// Hilfsfunktionen für die Hooks (wird mit require geladen, ist selbst kein Hook).

const CODE_ZEICHEN = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // ohne 0/O und 1/I, gut vorzulesen

module.exports = {
  CODE_ZEICHEN,

  // ISO-Zeit in PocketBase-Form, z. B. "2026-12-13 19:00:00.000Z"
  zeit(msAbJetzt) {
    return new Date(Date.now() + (msAbJetzt || 0)).toISOString().replace("T", " ")
  },

  fehler(text, status) {
    return new ApiError(status || 400, text)
  },

  // Alle verknüpften Personen müssen zur selben Familie gehören (keine fremden IDs einschleusen)
  pruefePersonen(app, record) {
    const fam = record.getString("family")
    for (const feld of ["persons", "brings", "picks_up"]) {
      if (!record.collection().fields.getByName(feld)) continue
      const ids = record.getStringSlice(feld)
      for (const id of ids) {
        let p
        try { p = app.findRecordById("persons", id) } catch (_) { p = null }
        if (!p || p.getString("family") !== fam) {
          throw new BadRequestError("Person gehört nicht zu dieser Familie.")
        }
      }
    }
  },

  // Lage der Serverabsprache (frei, sparsam oder pause) für die Gruppe "neu", 30 s zwischengespeichert
  lage(app) {
    const jetzt = Date.now()
    const alt = app.store().get("fz_lage")
    if (alt && jetzt - alt.t < 30000) return alt.wert
    let wert = "sparsam" // fehlt die Lage oder ist sie alt: sparsam (Regel der Absprache)
    try {
      const d = JSON.parse(toString($os.readFile("/run/serverabsprache/lage.json")))
      if (d && d.gueltigBis > jetzt) {
        const b = d.budget && (d.budget.familienzeit || d.budget.neu)
        if (b && b.level) wert = b.level
      }
    } catch (_) {}
    app.store().set("fz_lage", { t: jetzt, wert })
    return wert
  },
}
