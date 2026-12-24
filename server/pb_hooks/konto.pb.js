/// <reference path="../pb_data/types.d.ts" />
// Konto löschen im Web (Google Play verlangt einen Link) und Abruf der verschlüsselten Sicherung.

// ---------- Seite: https://…/konto-loeschen ----------
routerAdd("GET", "/konto-loeschen", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const seite = require(`${__hooks}/loeschseite.js`)
  const h = e.response.header()
  h.set("Cache-Control", "max-age=300")
  h.set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'")
  h.set("Referrer-Policy", "no-referrer")
  return e.html(200, seite(lib))
})

// ---------- Seite: https://…/datenschutz (Datenschutzerklärung, Link für Google Play) ----------
routerAdd("GET", "/datenschutz", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const seite = require(`${__hooks}/datenschutz.js`)
  const h = e.response.header()
  h.set("Cache-Control", "max-age=3600")
  h.set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'")
  h.set("Referrer-Policy", "no-referrer")
  h.set("X-Robots-Tag", "noindex, nofollow")
  return e.html(200, seite(lib, lib.anbieter(e.app)))
})

// ---------- Seite: https://…/lizenzen (freie Bausteine und Datenquellen) ----------
routerAdd("GET", "/lizenzen", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const seite = require(`${__hooks}/lizenzen.js`)
  const h = e.response.header()
  h.set("Cache-Control", "max-age=3600")
  h.set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'")
  h.set("Referrer-Policy", "no-referrer")
  return e.html(200, seite(lib))
})

// ---------- Seite: https://…/impressum (Anbieterkennzeichnung) ----------
routerAdd("GET", "/impressum", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const seite = require(`${__hooks}/impressum.js`)
  const h = e.response.header()
  h.set("Cache-Control", "max-age=3600")
  h.set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'")
  h.set("Referrer-Policy", "no-referrer")
  h.set("X-Robots-Tag", "noindex, nofollow")
  return e.html(200, seite(lib, lib.anbieter(e.app)))
})

// ---------- Löschen mit Wiederherstellungscode ----------
// {code, pruefen: true} zeigt nur, was gelöscht würde. {code} löscht (Ersteller: ganze Familie, siehe familie.pb.js).
routerAdd("POST", "/api/familienzeit/konto-loeschen", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const body = e.requestInfo().body || {}
  const code = String(body.code || "").toUpperCase().split("").filter((c) => lib.CODE_ZEICHEN.indexOf(c) >= 0).join("")
  const unbekannt = "Diesen Code kennen wir nicht. Bitte genau prüfen."
  if (code.length !== 24) throw new BadRequestError("Der Code hat 24 Zeichen. Bitte genau prüfen.")
  let u = null
  try { u = e.app.findAuthRecordByEmail("users", code.slice(0, 8).toLowerCase() + "@geraet.invalid") } catch (_) {}
  if (!lib.passwortStimmt(u, code.slice(8))) throw new BadRequestError(unbekannt)
  e.response.header().set("Cache-Control", "no-store")

  // Weitere Familien auf demselben Handy (abgeleitete Konten) gehören dazu
  const weitere = lib.weitereKonten(e.app, code.slice(8))
  if (body.pruefen) {
    const familieVon = (k) => {
      try { if (k.getString("family")) return e.app.findRecordById("families", k.getString("family")) } catch (_) {}
      return null
    }
    const fam = familieVon(u)
    return e.json(200, {
      name: u.getString("name"),
      familie: fam ? fam.getString("name") : "",
      ersteller: !!fam && fam.getString("owner") === u.id,
      mitglieder: fam ? e.app.countRecords("users", $dbx.hashExp({ family: fam.id })) : 0,
      weitere: weitere.map((k) => {
        const f = familieVon(k)
        return { familie: f ? f.getString("name") : "", ersteller: !!f && f.getString("owner") === k.id }
      }).filter((w) => w.familie),
    })
  }
  for (const k of weitere) e.app.delete(k)
  e.app.delete(u)
  return e.json(200, { geloescht: true })
})

// ---------- Verschlüsselte Sicherung für den zweiten Ort (Workflow „Sicherung“) ----------
// Die Datei verschlüsselt aktualisieren.sh nach der nächtlichen Sicherung mit dem öffentlichen Schlüssel
// aus server/aussensicherung/empfaenger.pem. Abruf nur mit dem Schlüssel, dessen SHA-256 in abruf.sha256 steht.
routerAdd("GET", "/api/familienzeit/sicherung", (e) => {
  let soll = ""
  try { soll = toString($os.readFile(`${__hooks}/../aussensicherung/abruf.sha256`)).trim().toLowerCase() } catch (_) {}
  const ist = $security.sha256(e.request.header.get("X-Abruf") || "")
  if (soll.length !== 64 || !$security.equal(ist, soll)) throw new ForbiddenError("Kein Zugriff.")
  const datei = `${e.app.dataDir()}/../aussen/sicherung.p7m`
  let info = null
  try { info = $os.stat(datei) } catch (_) {}
  if (!info) throw new NotFoundError("Noch keine Sicherung.")
  const h = e.response.header()
  h.set("Cache-Control", "no-store")
  h.set("X-Sicherung-Stand", String(info.modTime().unix()))
  return e.blob(200, "application/octet-stream", $os.readFile(datei))
})
