/// <reference path="../pb_data/types.d.ts" />
// Einladungen von außen: Vorschau für die App, Einladungsseite für den Link und App-Links-Datei.
// Anlegen und Einlösen stehen in familie.pb.js.

// ---------- Vorschau: wer lädt in welche Familie ein (vor dem Beitreten) ----------
routerAdd("GET", "/api/familienzeit/einladung/{code}", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const schutz = require(`${__hooks}/schutz.js`)
  schutz.codePruefen(e)
  const v = lib.einladung(e.app, e.request.pathValue("code"))
  if (!v) schutz.codeFalsch(e, lib.sauberCode(e.request.pathValue("code")))
  if (!v) throw new NotFoundError("Diese Einladung ist abgelaufen oder wurde schon benutzt.")
  e.response.header().set("Cache-Control", "no-store")
  return e.json(200, v)
})

// ---------- Einladungsseite: https://…/e/CODE ----------
// Mit installierter App öffnet Android den Link direkt in FamilienZeit (App Links).
// Sonst zeigt diese Seite Familie, Code und einen Knopf zum Öffnen oder Herunterladen.
routerAdd("GET", "/e/{code}", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const code = lib.sauberCode(e.request.pathValue("code"))
  const schutz = require(`${__hooks}/schutz.js`)
  schutz.codePruefen(e)
  const v = code.length === 8 ? lib.einladung(e.app, code) : null
  if (!v) schutz.codeFalsch(e, code)
  const h = e.response.header()
  h.set("Cache-Control", "no-store")
  const nonce = $security.randomString(24) // nur unser eigenes Skript läuft
  h.set("Content-Security-Policy", `default-src 'none'; style-src 'unsafe-inline'; script-src 'nonce-${nonce}'; img-src data:; base-uri 'none'; form-action 'none'; frame-ancestors 'none'`)
  h.set("Referrer-Policy", "no-referrer")
  h.set("X-Robots-Tag", "noindex, nofollow")
  return e.html(v ? 200 : 404, lib.einladungsSeite(code, v, nonce))
})

// ---------- Android App Links: Links zu /e/ öffnen direkt die App ----------
routerAdd("GET", "/.well-known/assetlinks.json", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  e.response.header().set("Cache-Control", "max-age=3600")
  return e.json(200, [{
    relation: ["delegate_permission/common.handle_all_urls"],
    target: { namespace: "android_app", package_name: lib.PAKET, sha256_cert_fingerprints: lib.FINGERABDRUECKE },
  }])
})
