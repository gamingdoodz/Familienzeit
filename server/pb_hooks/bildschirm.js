// Hilfen für bildschirm.pb.js (wird mit require geladen, ist selbst kein Hook).
const lib = require(`${__hooks}/lib.js`)

module.exports = {
  lib,
  KOPPEL_MIN: 10,
  // Abgelaufene Kopplungen weg
  aufraeumen(app) {
    try {
      for (const r of app.findRecordsByFilter("kopplungen", "bis < {:j}", "", 200, 0, { j: lib.zeit() })) app.delete(r)
    } catch (_) {}
  },
  // Offene Kopplung zum Code oder null
  offen(app, roh) {
    const code = lib.sauberCode(roh)
    if (code.length !== 8) return null
    try {
      return app.findFirstRecordByFilter("kopplungen", "code = {:c} && bis > {:j}", { c: code, j: lib.zeit() })
    } catch (_) {
      return null
    }
  },
  // Erwachsene (kein Bildschirm) einer Familie verbinden und trennen Bildschirme
  darfKoppeln(auth) {
    const rolle = auth.getString("role")
    return !!auth.getString("family") && !auth.getBool("bildschirm") && (rolle === "ersteller" || rolle === "erwachsener")
  },
}
