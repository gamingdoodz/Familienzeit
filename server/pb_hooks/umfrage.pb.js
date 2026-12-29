/// <reference path="../pb_data/types.d.ts" />
// „Wer kommt?“: Zu- und Absagen und Abstimmungen, meist zu einem Termin (event leer = Abstimmung ohne Termin).
//
// Der Link ist https://…/u#GEHEIMNIS. Was hinter dem # steht, schickt ein Browser nie an den Server. Die Seite rechnet
// daraus die Kennung (daran findet der Server die Umfrage) und den Schlüssel (bleibt im Browser), siehe web/umfrage.js
// und daten/Umfrage.kt in der App, beide immer zusammen ändern. Der Server sieht Frage, Termin, Namen und Antworten nie.
//
// GET  /api/familienzeit/umfragen?v=2        alle Umfragen der Familie zu Terminen, die dieses Konto sehen darf
// POST /api/familienzeit/umfragen { aktion, ... }
//      anlegen    { id, event, kennung, link, inhalt, bis, aussen, zeigen, anonym }
//      aendern    { id, inhalt?, link?, bis?, aussen?, zeigen?, beendet? }
//      antworten  { id, inhalt, schein (nur anonym) }     eigene Antwort, inhalt leer = zurückziehen (auch Kinder)
//      antwort_weg { id, antwort }   Antwort eines anderen löschen (Quatsch über den Link)
//      loeschen   { id }
// GET  /api/familienzeit/umfrage/{kennung}   für Gäste, ohne Konto. Gilt nur, solange die Familie den Link freigibt.
// POST /api/familienzeit/umfrage/{kennung} { schein, inhalt }   schein = zufällig, damit nur derselbe Browser ändern kann
//
// Anonym: Auch Stimmen der Familie liegen dann ohne Konto, Name und Zeit da, geändert werden sie mit dem Schein des Handys.
// Getrennt davon steht, welche Konten schon abgestimmt haben (gegen doppelte Stimmen); das gibt der Server nicht heraus.
// Was jemand wählt, kann er wie immer nicht lesen. Ergebnisse gibt es erst ab 3 Stimmen.

routerAdd("GET", "/api/familienzeit/umfragen", (e) => {
  e.response.header().set("Cache-Control", "no-store")
  return require(`${__hooks}/umfrage.js`).liste(e)
}, $apis.requireAuth("users"))

routerAdd("POST", "/api/familienzeit/umfragen", (e) => require(`${__hooks}/umfrage.js`).ausfuehren(e), $apis.requireAuth("users"))

routerAdd("GET", "/api/familienzeit/umfrage/{kennung}", (e) => {
  e.response.header().set("Cache-Control", "no-store")
  return require(`${__hooks}/umfrage.js`).gastSicht(e)
})

routerAdd("POST", "/api/familienzeit/umfrage/{kennung}", (e) => require(`${__hooks}/umfrage.js`).gastAntwort(e))

routerAdd("GET", "/u", (e) => {
  const h = e.response.header()
  h.set("Cache-Control", "no-cache")
  h.set("Content-Security-Policy", "default-src 'none'; style-src 'self'; script-src 'self'; connect-src 'self'; font-src 'self'; img-src 'self' data:; base-uri 'none'; form-action 'none'; frame-ancestors 'none'")
  h.set("X-Robots-Tag", "noindex, nofollow")
  return e.html(200, toString($os.readFile(`${__hooks}/web/umfrage.html`)))
})

cronAdd("familienzeit_umfragen", "23 3 * * *", () => {
  require(`${__hooks}/umfrage.js`).aufraeumen($app)
})

// Wer die Familie verlässt, nimmt seine Antworten mit
onRecordAfterUpdateSuccess((e) => {
  const alt = e.record.original().getString("family")
  if (alt && alt !== e.record.getString("family")) {
    try {
      for (const r of e.app.findRecordsByFilter("umfrage_antworten", "user = {:u}", "", 0, 0, { u: e.record.id })) e.app.delete(r)
    } catch (err) {
      console.log("Antworten aufräumen:", err)
    }
  }
  e.next()
}, "users")
