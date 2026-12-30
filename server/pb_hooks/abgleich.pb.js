/// <reference path="../pb_data/types.d.ts" />
// Sparsamer Abgleich: ein Aufruf liefert alle Änderungen der eigenen Familie seit dem letzten Stand.
// GET /api/familienzeit/abgleich?p=<stand>&e=<stand>&t=<stand>&s=<stand>&a=<stand>&l=<stand>&m=<stand>&i=<stand>&n=<stand>&g=<stand>
//   p = persons, e = events, t = templates, s = shopping (Einkaufsliste), a = tasks (Aufgaben), l = task_log (Haken), m = meals (Essensplan), i = infos (Wichtige Infos), n = notes (Pinnwand, nur wenn gefragt), g = tombstones (Löschliste); leer = alles (g: nichts, erst ab jetzt)
// Antwort: { ich: {family, role, state, behalten (Jahre, 0 = alles), gesperrt (nur ohne Familie)}, beitritte (nur Ersteller: wer auf Bestätigung wartet), tresor (bei v=2, siehe lib.tresorLage), lage, jetzt, mehr, persons: [...], events: [...], templates: [...], shopping: [...], tasks: [...], task_log: [...], meals: [...], infos: [...], notes: [...], tombstones: [...] }
// "mehr" = es gibt noch mehr, gleich noch mal mit den neuen Ständen fragen (höchstens 300 je Sammlung pro Aufruf).
routerAdd("GET", "/api/familienzeit/abgleich", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const GRENZE = 300
  const fam = e.auth.getString("family")
  const q = e.request.url.query()
  const antwort = {
    ich: { family: fam, role: e.auth.getString("role"), state: "", behalten: 0 },
    lage: lib.lage(e.app),
    kann: ["sicht", "sicht_mit", "geteilt", "umfragen", "pinnwand"], // „Wer sieht das?“: der Server hält verborgene Termine zurück; geteilt: „Auch zeigen in“; umfragen: „Wer kommt?“; pinnwand: Zettel
    umfragen: "", // Stand der Umfragen: nur wenn er sich ändert, holt das Handy sie (umfrage.pb.js)
    jetzt: lib.zeit(),
    mehr: false,
    persons: [], events: [], templates: [], shopping: [], tasks: [], task_log: [], meals: [], infos: [], notes: [], tombstones: [],
  }
  e.response.header().set("Cache-Control", "no-store")
  if (!fam) {
    antwort.ich.gesperrt = e.app.countRecords("sperren", $dbx.hashExp({ user: e.auth.id })) > 0
    return e.json(200, antwort)
  }
  try {
    const f = e.app.findRecordById("families", fam)
    antwort.ich.state = f.getString("state")
    antwort.ich.behalten = f.getInt("behalten") // so viele Jahre bleiben vergangene Termine
  } catch (_) {}
  // v=2: App mit Verschlüsselung, sie bekommt die Lage dazu. v=3: kann auch Stufe 2. v=4: auch Abo-Links ohne lesbare Kopie. v=5: Ersteller kann Beitritte bestätigen. nur=tresor: nur das (ohne Daten).
  const v = String(q.get("v") || "")
  lib.appMerken(e.app, e.auth, v === "5" ? 4 : v === "4" ? 3 : v === "3" ? 2 : 0)
  if (["2", "3", "4", "5"].indexOf(v) >= 0) antwort.tresor = lib.tresorLage(e.app, e.auth, fam)
  if (String(q.get("nur") || "") === "tresor") return e.json(200, antwort)
  antwort.umfragen = require(`${__hooks}/umfrage.js`).stand(e.app, fam)
  if (e.auth.getString("role") === "ersteller") antwort.beitritte = lib.beitritte(e.app, fam)
  const sauber = (s) => /^[0-9TZ:. \-]{0,30}$/.test(s) ? s : ""
  for (const [coll, k] of [["persons", "p"], ["events", "e"], ["templates", "t"], ["shopping", "s"], ["tasks", "a"], ["task_log", "l"], ["meals", "m"], ["infos", "i"], ["notes", "n"], ["tombstones", "g"]]) {
    const seit = sauber(String(q.get(k) || ""))
    if (coll === "notes" && !q.has(k)) continue // ältere App kennt die Pinnwand nicht
    if (coll === "tombstones" && !seit) continue // erster Abgleich: Gelöschtes ist ohnehin nicht dabei
    const filter = seit ? "family = {:f} && updated >= {:s}" : "family = {:f}"
    const recs = e.app.findRecordsByFilter(coll, filter, "updated", GRENZE, 0, { f: fam, s: seit })
    antwort[coll] = recs
    if (coll === "events") {
      // „Wer sieht das?“: Verborgenes gar nicht herausgeben, nur Kennung und Zeit (damit das Handy es entfernt)
      let konten = null
      const kontoVon = (pid) => {
        if (!konten) {
          konten = {}
          for (const p of e.app.findRecordsByFilter("persons", "family = {:f}", "", 0, 0, { f: fam })) konten[p.id] = p.getString("user")
        }
        return konten[pid] || ""
      }
      antwort.events = recs.filter((r) => lib.sichtbarFuer(r, e.auth, kontoVon))
      antwort.verborgen = recs.filter((r) => !lib.sichtbarFuer(r, e.auth, kontoVon)).map((r) => ({ id: r.id, updated: r.getString("updated") }))
    }
    if (recs.length >= GRENZE) antwort.mehr = true
  }
  return e.json(200, antwort)
}, $apis.requireAuth("users"))

// Schulferien für die App (Datei server/daten/ferien.json, Quelle OpenHolidays API, ODbL 1.0).
// GET /api/familienzeit/ferien?stand=<stand der App> → 204 wenn die App schon den Stand hat, sonst die Datei.
// Die App fragt höchstens einmal im Monat, ohne Konto.
routerAdd("GET", "/api/familienzeit/ferien", (e) => {
  const roh = $os.readFile(`${__hooks}/../daten/ferien.json`)
  const text = toString(roh)
  const stand = (text.match(/"stand":"([0-9a-f]{1,40})"/) || [])[1] || ""
  e.response.header().set("Cache-Control", "no-cache")
  if (stand && String(e.request.url.query().get("stand") || "") === stand) return e.noContent(204)
  return e.blob(200, "application/json; charset=utf-8", roh)
})
