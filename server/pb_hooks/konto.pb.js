/// <reference path="../pb_data/types.d.ts" />
// Konto löschen im Web (Google Play verlangt einen Link) und Abruf der verschlüsselten Sicherung.

// ---------- Seite: https://…/konto-loeschen ----------
routerAdd("GET", "/konto-loeschen", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const seite = require(`${__hooks}/loeschseite.js`)
  const h = e.response.header()
  h.set("Cache-Control", "max-age=300")
  const nonce = $security.randomString(24) // nur unser eigenes Skript läuft
  h.set("Content-Security-Policy", `default-src 'none'; style-src 'unsafe-inline'; script-src 'nonce-${nonce}'; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'`)
  h.set("Referrer-Policy", "no-referrer")
  return e.html(200, seite(lib, nonce))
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
// Die Seite rechnet im Browser und schickt nur Abgeleitetes: {kennung, passwort, weitere: [{kennung, passwort}]}
// (gleiche Rechnung wie anmeldePasswort und weitererZugang in lib.js). Der Code selbst könnte den Familienschlüssel öffnen.
// Mit pruefen: true zeigt sie nur, was gelöscht würde, sonst löscht sie (Ersteller: ganze Familie, siehe familie.pb.js).
routerAdd("POST", "/api/familienzeit/konto-loeschen", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const body = e.requestInfo().body || {}
  const unbekannt = "Diesen Code kennen wir nicht. Bitte genau prüfen."
  const konto = (kennung) => {
    const k = String(kennung || "").toLowerCase()
    if (!/^[a-z0-9]{8}$/.test(k)) return null
    try { return e.app.findAuthRecordByEmail("users", k + "@geraet.invalid") } catch (_) { return null }
  }
  e.response.header().set("Cache-Control", "no-store")
  let u = null
  let weitere = [] // Weitere Familien auf demselben Handy (abgeleitete Konten) gehören dazu
  if (body.kennung) {
    u = konto(body.kennung)
    if (!u || !u.validatePassword(String(body.passwort || ""))) throw new BadRequestError(unbekannt)
    for (const w of (Array.isArray(body.weitere) ? body.weitere : []).slice(0, lib.WEITERE_PLAETZE)) {
      const k = konto(w && w.kennung)
      if (k && k.id !== u.id && k.validatePassword(String((w && w.passwort) || ""))) weitere.push(k)
    }
  } else {
    // Ältere Browser und Konten, deren App noch nicht umgestellt hat
    const code = String(body.code || "").toUpperCase().split("").filter((c) => lib.CODE_ZEICHEN.indexOf(c) >= 0).join("")
    if (code.length !== 24) throw new BadRequestError("Der Code hat 24 Zeichen. Bitte genau prüfen.")
    u = konto(code.slice(0, 8))
    if (!lib.passwortStimmt(u, code.slice(8))) throw new BadRequestError(unbekannt)
    weitere = lib.weitereKonten(e.app, code.slice(8))
  }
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
