/// <reference path="../pb_data/types.d.ts" />
// Meine Geräte (Migration 1700000017): eigener Zugang pro Handy, einzeln abmelden, Wiederherstellungscode erneuern.

// ---------- Neues Handy meldet sich an (nach dem Anmelden mit dem Code) ----------
// {geraet, name, geheim, haupt?} → {id}. geheim kennt nur das Handy, hier steht nur der SHA-256.
routerAdd("POST", "/api/familienzeit/geraet/neu", (e) => {
  const me = e.auth
  if (me.getBool("bildschirm")) throw new ForbiddenError("Bildschirme haben keine Geräte.")
  const body = e.requestInfo().body || {}
  const geraet = String(body.geraet || "").replace(/[^A-Za-z0-9-]/g, "").slice(0, 40)
  const geheim = String(body.geheim || "")
  const name = String(body.name || "").replace(/[<>"'&\u0000-\u001f]/g, "").trim().slice(0, 60)
  if (geraet.length < 16 || geheim.length < 32) throw new BadRequestError("Ungültiger Gerätezugang.")
  // Dasselbe Handy (z. B. App neu eingerichtet): alten Eintrag ersetzen
  for (const alt of e.app.findRecordsByFilter("geraete", "konto = {:k} && geraet = {:g}", "", 0, 0, { k: me.id, g: geraet })) e.app.delete(alt)
  if (e.app.countRecords("geraete", $dbx.hashExp({ konto: me.id })) >= 20) throw new BadRequestError("Zu viele Geräte. Bitte alte unter „Meine Geräte“ abmelden.")
  const r = new Record(e.app.findCollectionByNameOrId("geraete"))
  r.set("konto", me.id)
  const haupt = String(body.haupt || "")
  if (haupt && haupt !== me.id) r.set("haupt", haupt)
  r.set("geraet", geraet)
  r.set("name", name)
  r.set("geheim", $security.sha256(geheim))
  r.set("zuletzt", new DateTime())
  e.app.save(r)
  e.response.header().set("Cache-Control", "no-store")
  return e.json(200, { id: r.id })
}, $apis.requireAuth("users"))

// ---------- Anmelden mit dem Gerätezugang ----------
// {id, geheim} → wie auth-with-password. 404 = dieses Handy wurde abgemeldet.
routerAdd("POST", "/api/familienzeit/geraet/anmelden", (e) => {
  const body = e.requestInfo().body || {}
  e.response.header().set("Cache-Control", "no-store")
  let g = null
  try { g = e.app.findRecordById("geraete", String(body.id || "")) } catch (_) {}
  if (!g || !$security.equal($security.sha256(String(body.geheim || "")), g.getString("geheim"))) {
    throw new NotFoundError("Dieses Handy wurde abgemeldet.")
  }
  let u = null
  try { u = e.app.findRecordById("users", g.getString("konto")) } catch (_) {}
  if (!u) throw new NotFoundError("Dieses Handy wurde abgemeldet.")
  g.set("zuletzt", new DateTime())
  e.app.save(g)
  return $apis.recordAuthResponse(e, u, "password")
})

// ---------- Ein Handy abmelden ----------
// {id}: das Handy verliert seinen Zugang, auch für weitere Familien auf ihm. Alle Anmeldungen der Konten werden
// ungültig, die übrigen Handys melden sich still mit ihrem eigenen Zugang neu an. Die Familien der Konten wechseln den
// Familienschlüssel (wie wenn jemand geht), damit der alte Schlüssel auf dem abgemeldeten Handy für Neues nichts taugt.
routerAdd("POST", "/api/familienzeit/geraet/abmelden", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const me = e.auth
  const id = String((e.requestInfo().body || {}).id || "")
  let g = null
  try { g = e.app.findRecordById("geraete", id) } catch (_) {}
  if (!g || (g.getString("konto") !== me.id && g.getString("haupt") !== me.id)) throw new NotFoundError("Gerät nicht gefunden.")
  const alle = e.app.findRecordsByFilter("geraete", "geraet = {:g} && (konto = {:k} || haupt = {:k})", "", 0, 0, { g: g.getString("geraet"), k: me.id })
  const familien = []
  e.app.runInTransaction((tx) => {
    const konten = {}
    for (const r of alle) {
      konten[r.getString("konto")] = true
      tx.delete(r)
    }
    for (const kid of Object.keys(konten)) {
      try {
        const u = tx.findRecordById("users", kid)
        u.refreshTokenKey()
        tx.save(u)
        if (u.getString("family")) familien.push(u.getString("family"))
      } catch (_) {}
    }
  })
  for (const f of familien) lib.wechselVormerken(e.app, f)
  return e.json(200, { abgemeldet: alle.length })
}, $apis.requireAuth("users"))

// ---------- Wiederherstellungscode erneuern ----------
// Der Server sieht den Code nie (sonst könnte er mit dem neuen Code die Code-Kopie des Familienschlüssels öffnen).
// Die App schickt nur Abgeleitetes: {alt, neu} = Anmelde-Passwörter (Verschluesselung.anmeldePasswort) des alten und
// neuen Codes, weitere = [{alt: {kennung, passwort}, neu: {kennung, passwort}}] für die Konten der weiteren Familien
// (Ableitung.zugang). Die Code-Kopien des Familienschlüssels fallen weg (die App legt sie mit dem neuen Code neu an).
// Antwort wie auth-with-password, mit neuem Token für dieses Handy.
routerAdd("POST", "/api/familienzeit/code-neu", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const me = e.auth
  const body = e.requestInfo().body || {}
  const alt = String(body.alt || "")
  const neu = String(body.neu || "")
  const sauber = (t) => String(t || "").toUpperCase().split("").filter((c) => lib.CODE_ZEICHEN.indexOf(c) >= 0).join("")
  const zugang = (z) => ({ kennung: sauber(z && z.kennung), passwort: String((z && z.passwort) || "") })
  const weitere = (Array.isArray(body.weitere) ? body.weitere : []).slice(0, lib.WEITERE_PLAETZE)
    .map((w) => ({ alt: zugang(w && w.alt), neu: zugang(w && w.neu) }))
  if (alt.length < 16 || neu.length < 16 || alt.length > 100 || neu.length > 100) throw new BadRequestError("Ungültiger Code.")
  for (const w of weitere) {
    if (w.alt.kennung.length !== 8 || w.neu.kennung.length !== 8 || w.alt.passwort.length < 16 || w.neu.passwort.length < 16) throw new BadRequestError("Ungültiger Zugang.")
  }
  if (me.getBool("bildschirm") || !me.getString("email").endsWith("@geraet.invalid")) throw new ForbiddenError("Nur für Handys.")
  if (!me.validatePassword(alt)) throw new BadRequestError("Der bisherige Code stimmt nicht.")
  e.app.runInTransaction((tx) => {
    const ids = [me.id]
    for (const w of weitere) {
      let k = null
      try { k = tx.findAuthRecordByEmail("users", w.alt.kennung.toLowerCase() + "@geraet.invalid") } catch (_) {}
      if (!k || k.id === me.id || !k.validatePassword(w.alt.passwort)) continue
      k.set("email", w.neu.kennung.toLowerCase() + "@geraet.invalid")
      k.setPassword(w.neu.passwort)
      k.refreshTokenKey()
      tx.save(k)
      ids.push(k.id)
    }
    const u = tx.findRecordById("users", me.id)
    u.setPassword(neu)
    u.set("code_stand", u.getInt("code_stand") + 1)
    u.refreshTokenKey()
    tx.save(u)
    for (const kid of ids) {
      for (const s of tx.findRecordsByFilter("schluessel", "user = {:u} && art = 'code'", "", 0, 0, { u: kid })) tx.delete(s)
    }
  })
  e.response.header().set("Cache-Control", "no-store")
  return $apis.recordAuthResponse(e, e.app.findRecordById("users", me.id), "password")
}, $apis.requireAuth("users"))
