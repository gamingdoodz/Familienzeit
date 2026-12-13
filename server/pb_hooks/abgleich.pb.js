/// <reference path="../pb_data/types.d.ts" />
// Sparsamer Abgleich: ein Aufruf liefert alle Änderungen der eigenen Familie seit dem letzten Stand.
// GET /api/familienzeit/abgleich?p=<stand>&e=<stand>&t=<stand>&g=<stand>
//   p = persons, e = events, t = templates, g = tombstones (Löschliste); leer = alles (g: nichts, erst ab jetzt)
// Antwort: { ich: {family, role}, lage, jetzt, mehr, persons: [...], events: [...], templates: [...], tombstones: [...] }
// "mehr" = es gibt noch mehr, gleich noch mal mit den neuen Ständen fragen (höchstens 300 je Sammlung pro Aufruf).
routerAdd("GET", "/api/familienzeit/abgleich", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const GRENZE = 300
  const fam = e.auth.getString("family")
  const q = e.request.url.query()
  const antwort = {
    ich: { family: fam, role: e.auth.getString("role") },
    lage: lib.lage(e.app),
    jetzt: lib.zeit(),
    mehr: false,
    persons: [], events: [], templates: [], tombstones: [],
  }
  e.response.header().set("Cache-Control", "no-store")
  if (!fam) return e.json(200, antwort)
  const sauber = (s) => /^[0-9TZ:. \-]{0,30}$/.test(s) ? s : ""
  for (const [coll, k] of [["persons", "p"], ["events", "e"], ["templates", "t"], ["tombstones", "g"]]) {
    const seit = sauber(String(q.get(k) || ""))
    if (coll === "tombstones" && !seit) continue // erster Abgleich: Gelöschtes ist ohnehin nicht dabei
    const filter = seit ? "family = {:f} && updated >= {:s}" : "family = {:f}"
    const recs = e.app.findRecordsByFilter(coll, filter, "updated", GRENZE, 0, { f: fam, s: seit })
    antwort[coll] = recs
    if (recs.length >= GRENZE) antwort.mehr = true
  }
  return e.json(200, antwort)
}, $apis.requireAuth("users"))
