/// <reference path="../pb_data/types.d.ts" />
// Downloads für die App (/laden/…), Version für Handys ohne Google Play, freie Daten (/daten/…)
// und die Annahme neuer Fassungen vom Workflow „Lieferung“. Einzelheiten in laden.js.

routerAdd("GET", "/laden/{datei}", (e) => {
  const l = require(`${__hooks}/laden.js`)
  const name = e.request.pathValue("datei")
  const d = Object.keys(l.DATEIEN).indexOf(name) >= 0 ? l.DATEIEN[name] : null
  if (!d || d.intern) throw new NotFoundError("Nicht gefunden.")
  if (!l.da(`${l.ordner(e.app)}/${name}`)) return e.redirect(302, d.ersatz)
  const h = e.response.header()
  h.set("Content-Type", d.typ)
  h.set("Content-Disposition", `attachment; filename="${name}"`)
  h.set("Cache-Control", "no-cache")
  l.mehrZeit(e)
  return e.fileFS($os.dirFS(l.ordner(e.app)), name)
})

// Welche Fassung liegt als APK bereit (build), welche bietet Google Play an (play)? Die App nimmt, was zu ihr passt.
routerAdd("GET", "/api/familienzeit/version", (e) => {
  const l = require(`${__hooks}/laden.js`)
  const apk = l.stand(e.app)["FamilienZeit.apk"]
  e.response.header().set("Cache-Control", "max-age=300")
  return e.json(200, { build: apk ? apk.build : 0, play: l.playStand(e.app) })
})

// Verzeichnisse unter freier Lizenz (ODbL, CC BY-SA) müssen öffentlich abrufbar bleiben
routerAdd("GET", "/daten/{datei}", (e) => {
  const wo = {
    "ferien.json": `${__hooks}/../daten`,
    "abfall-orte.json": `${__hooks}/../daten`,
    "LIZENZ.md": `${__hooks}/../daten`,
    "rezepte.json": `${__hooks}/../../app/src/main/resources`,
  }
  const name = e.request.pathValue("datei")
  if (Object.keys(wo).indexOf(name) < 0) throw new NotFoundError("Nicht gefunden.")
  if (name === "LIZENZ.md") e.response.header().set("Content-Type", "text/plain; charset=utf-8")
  return e.fileFS($os.dirFS(wo[name]), name)
})

// ---------- Annahme, nur mit X-Abruf ----------
routerAdd("GET", "/api/familienzeit/lieferung", (e) => {
  const l = require(`${__hooks}/laden.js`)
  if (!l.darf(e)) throw new ForbiddenError("Kein Zugriff.")
  return e.json(200, { dateien: l.stand(e.app), server: l.serverStand(), anbieter: l.anbieterStand(e.app) })
})

// Name des Anbieters für Impressum und Datenschutz (steht nicht im öffentlichen Code)
routerAdd("POST", "/api/familienzeit/anbieter", (e) => {
  const l = require(`${__hooks}/laden.js`)
  if (!l.darf(e)) throw new ForbiddenError("Kein Zugriff.")
  const name = String((e.requestInfo().body || {}).name || "").trim()
  if (!name || name.length > 100) throw new BadRequestError("Name fehlt.")
  $os.writeFile(`${l.basis(e.app)}/anbieter.txt`, name, 0o640)
  return e.json(200, { anbieter: l.anbieterStand(e.app) })
})

routerAdd("POST", "/api/familienzeit/lieferung/{datei}", (e) => {
  const l = require(`${__hooks}/laden.js`)
  if (!l.darf(e)) throw new ForbiddenError("Kein Zugriff.")
  return e.json(200, l.holen(e, e.request.pathValue("datei"), e.requestInfo().body))
})

// Diese Version hat Google Play veröffentlicht (Workflow „Freigabe“)
routerAdd("POST", "/api/familienzeit/freigabe", (e) => {
  const l = require(`${__hooks}/laden.js`)
  if (!l.darf(e)) throw new ForbiddenError("Kein Zugriff.")
  const build = Number((e.requestInfo().body || {}).build)
  if (!(build > 0) || build !== Math.floor(build)) throw new BadRequestError("Version fehlt.")
  l.freigeben(e.app, build)
  return e.json(200, { freigegeben: build, hinweis: l.playStand(e.app) })
})

// Ergebnis der täglichen Sicherheitsprüfung (server/sicherheit.sh): welche Bereiche offen sind, Einzelheiten nur verschlüsselt
routerAdd("GET", "/api/familienzeit/sicherheit", (e) => {
  const l = require(`${__hooks}/laden.js`)
  if (!l.darf(e)) throw new ForbiddenError("Kein Zugriff.")
  const ordner = `${l.basis(e.app)}/bericht`
  if (!l.da(`${ordner}/sicherheit.json`)) throw new NotFoundError("Noch keine Prüfung.")
  e.response.header().set("Cache-Control", "no-store")
  const kurz = JSON.parse(toString($os.readFile(`${ordner}/sicherheit.json`)))
  return e.json(200, { zeit: kurz.zeit, offen: kurz.offen, bericht: toString($os.readFile(`${ordner}/sicherheit.pem`)) })
})
