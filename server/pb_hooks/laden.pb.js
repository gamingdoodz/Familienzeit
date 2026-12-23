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

// Welche Fassung liegt als APK bereit? (fragen nur Handys, auf denen die App nicht aus Google Play kommt)
routerAdd("GET", "/api/familienzeit/version", (e) => {
  const apk = require(`${__hooks}/laden.js`).stand(e.app)["FamilienZeit.apk"]
  e.response.header().set("Cache-Control", "max-age=300")
  return e.json(200, { build: apk ? apk.build : 0 })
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
  return e.json(200, { dateien: l.stand(e.app), server: l.serverStand() })
})

routerAdd("POST", "/api/familienzeit/lieferung/{datei}/{teil}", (e) => {
  const l = require(`${__hooks}/laden.js`)
  if (!l.darf(e)) throw new ForbiddenError("Kein Zugriff.")
  const name = e.request.pathValue("datei")
  const teil = e.request.pathValue("teil")
  if (teil === "fertig") l.fertig(e, name, e.requestInfo().body)
  else l.teil(e, name, teil)
  return e.json(200, { ok: true })
})
