/// <reference path="../pb_data/types.d.ts" />
// Bildschirme: die Web-Oberfläche (PC, Tablet, Wandbildschirm) als eigenes Gerät der Familie, ohne Anmeldung.
//
// Ablauf:
// 1. Browser: POST /api/familienzeit/bildschirm/start {pub, geraet} → {code, abhol, bis}. pub ist sein öffentlicher
//    Schlüssel (ECDH P-256, wie bei den Handys), abhol ein Geheimnis nur für ihn. Er zeigt einen QR-Code mit
//    https://…/k/CODE#<Fingerabdruck von pub> (der Fingerabdruck geht nie an den Server, das Handy prüft ihn).
// 2. Handy (Erwachsener): GET /api/familienzeit/bildschirm/info?code=… zeigt, was verbunden wird,
//    POST /api/familienzeit/bildschirm/koppeln {code, name, rolle} legt das Bildschirm-Konto in der Familie an.
//    Den Familienschlüssel bekommt der Bildschirm danach wie jedes Gerät vom nächsten Handy (tresorLage „fehlen“).
// 3. Browser: POST /api/familienzeit/bildschirm/abholen {code, abhol} → Zugang (einmal), danach normal anmelden.
// Trennen: POST /api/familienzeit/bildschirm/trennen {user} (Erwachsene der Familie oder der Bildschirm selbst)
// löscht das Konto; die Familie wechselt danach den Schlüssel (tresor.pb.js), der Browser kann nichts mehr lesen.

// ---------- 1. Browser beginnt ----------
routerAdd("POST", "/api/familienzeit/bildschirm/start", (e) => {
  const b = require(`${__hooks}/bildschirm.js`)
  const body = e.requestInfo().body || {}
  const pub = String(body.pub || "")
  if (!/^[A-Za-z0-9+/]{80,200}$/.test(pub)) throw new BadRequestError("Schlüssel ungültig.")
  const geraet = String(body.geraet || "").replace(/[<>"'&\u0000-\u001f]/g, "").slice(0, 60)
  b.aufraeumen(e.app)
  if (e.app.countRecords("kopplungen") > 5000) throw new ApiError(429, "Gerade zu viele. Bitte gleich noch mal.")
  const abhol = $security.randomString(40)
  const r = new Record(e.app.findCollectionByNameOrId("kopplungen"))
  r.set("code", $security.randomStringWithAlphabet(8, b.lib.CODE_ZEICHEN))
  r.set("pub", pub)
  r.set("abhol", $security.sha256(abhol))
  r.set("geraet", geraet)
  r.set("bis", b.lib.zeit(b.KOPPEL_MIN * 60 * 1000))
  e.app.save(r)
  e.response.header().set("Cache-Control", "no-store")
  return e.json(200, { code: r.getString("code"), abhol, bis: r.getString("bis") })
})

// ---------- 2a. Handy fragt, was verbunden wird ----------
routerAdd("GET", "/api/familienzeit/bildschirm/info", (e) => {
  const b = require(`${__hooks}/bildschirm.js`)
  if (!b.darfKoppeln(e.auth)) throw new ForbiddenError("Nur Erwachsene einer Familie verbinden Bildschirme.")
  const k = b.offen(e.app, e.request.url.query().get("code"))
  if (!k || k.getString("user")) throw new NotFoundError("Code ungültig oder abgelaufen.")
  e.response.header().set("Cache-Control", "no-store")
  return e.json(200, { code: k.getString("code"), geraet: k.getString("geraet"), fp: $security.sha256(k.getString("pub")).slice(0, 16), bis: k.getString("bis") })
}, $apis.requireAuth("users"))

// ---------- 2b. Handy verbindet ----------
routerAdd("POST", "/api/familienzeit/bildschirm/koppeln", (e) => {
  const b = require(`${__hooks}/bildschirm.js`)
  const me = e.auth
  if (!b.darfKoppeln(me)) throw new ForbiddenError("Nur Erwachsene einer Familie verbinden Bildschirme.")
  const body = e.requestInfo().body || {}
  const rolle = body.rolle === "kind" ? "kind" : "erwachsener"
  const name = String(body.name || "").trim().slice(0, 40) || "Bildschirm"
  const fam = me.getString("family")
  if (e.app.countRecords("users", $dbx.exp("family = {:f} AND bildschirm = true", { f: fam })) >= 10) {
    throw new BadRequestError("Höchstens 10 Bildschirme pro Familie. Bitte einen alten trennen.")
  }
  let neu = null
  e.app.runInTransaction((tx) => {
    const k = b.offen(tx, body.code)
    if (!k || k.getString("user")) throw new NotFoundError("Code ungültig oder abgelaufen.")
    if (body.fp && String(body.fp) !== $security.sha256(k.getString("pub")).slice(0, 16)) throw new BadRequestError("Der Code passt nicht zu diesem Bildschirm.")
    const u = new Record(tx.findCollectionByNameOrId("users"))
    u.set("email", $security.randomStringWithAlphabet(12, "abcdefghijkmnpqrstuvwxyz23456789") + "@bildschirm.invalid")
    u.setPassword($security.randomString(40))
    u.set("name", name)
    u.set("family", fam)
    u.set("role", rolle)
    u.set("bildschirm", true)
    u.set("gekoppelt_von", me.id)
    u.set("pub", k.getString("pub"))
    tx.save(u)
    k.set("user", u.id)
    tx.save(k)
    neu = u
  })
  return e.json(200, { id: neu.id, name, rolle })
}, $apis.requireAuth("users"))

// ---------- 3. Browser holt seinen Zugang ab (einmal) ----------
routerAdd("POST", "/api/familienzeit/bildschirm/abholen", (e) => {
  const b = require(`${__hooks}/bildschirm.js`)
  const body = e.requestInfo().body || {}
  e.response.header().set("Cache-Control", "no-store")
  const k = b.offen(e.app, body.code)
  if (!k || !$security.equal($security.sha256(String(body.abhol || "")), k.getString("abhol"))) throw new NotFoundError("Abgelaufen. Bitte neu verbinden.")
  if (!k.getString("user")) return e.json(202, { wartet: true })
  let antwort = null
  e.app.runInTransaction((tx) => {
    const u = tx.findRecordById("users", k.getString("user"))
    const passwort = $security.randomStringWithAlphabet(32, b.lib.CODE_ZEICHEN)
    u.setPassword(passwort)
    tx.save(u)
    tx.delete(tx.findRecordById("kopplungen", k.id))
    let familie = ""
    try { familie = tx.findRecordById("families", u.getString("family")).getString("name") } catch (_) {}
    antwort = { email: u.getString("email"), passwort, id: u.id, name: u.getString("name"), rolle: u.getString("role"), familie }
  })
  return e.json(200, antwort)
})

// ---------- Trennen ----------
routerAdd("POST", "/api/familienzeit/bildschirm/trennen", (e) => {
  const b = require(`${__hooks}/bildschirm.js`)
  const me = e.auth
  const uid = String((e.requestInfo().body || {}).user || me.id)
  let u = null
  try { u = e.app.findRecordById("users", uid) } catch (_) {}
  if (!u || !u.getBool("bildschirm")) throw new NotFoundError("Bildschirm nicht gefunden.")
  const selbst = u.id === me.id
  if (!selbst && (!b.darfKoppeln(me) || u.getString("family") !== me.getString("family"))) throw new ForbiddenError("Nur Erwachsene der Familie.")
  e.app.delete(u)
  return e.json(200, { ok: true })
}, $apis.requireAuth("users"))

// Bildschirme verlassen die Familie nicht selbst (dafür gibt es Trennen) und gründen keine
onRecordCreateRequest((e) => {
  if (e.auth && e.auth.getBool("bildschirm")) throw new ForbiddenError("Ein Bildschirm gründet keine Familie.")
  e.next()
}, "families")

// Familie gelöscht: ihre Bildschirme gibt es nicht mehr (gesperrte anderer Familien warten weiter)
onRecordAfterDeleteSuccess((e) => {
  try {
    for (const u of e.app.findRecordsByFilter("users", "bildschirm = true && family = ''", "", 0, 0)) {
      if (!e.app.countRecords("sperren", $dbx.hashExp({ user: u.id }))) e.app.delete(u)
    }
  } catch (err) {
    console.log("Bildschirme aufräumen:", err)
  }
  e.next()
}, "families")

// ---------- Seite zum QR-Code: https://…/k/CODE ----------
// Öffnet die App (App Link), sonst eine kurze Erklärung mit Knopf.
routerAdd("GET", "/k/{code}", (e) => {
  const lib = require(`${__hooks}/lib.js`)
  const code = lib.sauberCode(e.request.pathValue("code"))
  const app = `intent://k/${code}#Intent;scheme=familienzeit;package=${lib.PAKET};S.browser_fallback_url=${encodeURIComponent(lib.HERUNTERLADEN)};end`
  const h = e.response.header()
  h.set("Cache-Control", "no-store")
  const nonce = $security.randomString(24) // nur unser eigenes Skript läuft
  h.set("Content-Security-Policy", `default-src 'none'; style-src 'unsafe-inline'; script-src 'nonce-${nonce}'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'`)
  h.set("Referrer-Policy", "no-referrer")
  return e.html(200, `<!doctype html><html lang="de"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><meta name="robots" content="noindex,nofollow">
<title>Bildschirm verbinden · FamilienZeit</title><style>${lib.STIL}</style></head>
<body><div class="hof"></div><main><div class="karte">
<p class="von">FamilienZeit</p><h1>Bildschirm verbinden</h1>
<p class="text">Öffne den Code in der FamilienZeit-App auf deinem Handy. Dort bestätigst du, was der Bildschirm sehen darf.</p>
<p style="margin:24px 0 0"><a class="knopf" id="oeffnen" href="${lib.esc(app)}">In FamilienZeit öffnen</a></p>
<div class="code-box"><p class="klein">Oder in der App unter Einstellungen → Familie → Bildschirme diesen Code eingeben</p>
<div class="code">${code.split("").map((c, i) => (i === 4 ? '<span class="luecke"></span>' : "") + `<span class="k" style="--i:${i}">${lib.esc(c)}</span>`).join("")}</div></div>
</div><footer>FamilienZeit · Der Familienkalender</footer></main>
<script nonce="${nonce}">(function(){var o=document.getElementById("oeffnen"),fp=(location.hash||"").slice(1);if(/^[0-9a-f]{16}$/.test(fp))o.href=o.href.replace("intent://k/${code}#","intent://k/${code}/"+fp+"#");if(/Android/i.test(navigator.userAgent))setTimeout(function(){location.href=o.href},300)})()</script>
</body></html>`)
})

// ---------- Web-Oberfläche: https://…/web/ (Dateien aus pb_hooks/web) ----------
// Nur die nackte Adresse eingetippt: gleich zur Web-Oberfläche
routerAdd("GET", "/{$}", (e) => e.redirect(302, "/web/"))
routerAdd("GET", "/web", (e) => e.redirect(302, "/web/"))
routerAdd("GET", "/web/{pfad...}", (e) => {
  const TYPEN = {
    html: "text/html; charset=utf-8", js: "text/javascript; charset=utf-8", css: "text/css; charset=utf-8",
    svg: "image/svg+xml", png: "image/png", ttf: "font/ttf", woff2: "font/woff2", json: "application/manifest+json",
    webmanifest: "application/manifest+json", txt: "text/plain; charset=utf-8",
  }
  let pfad = String(e.request.pathValue("pfad") || "")
  if (pfad === "" || pfad.endsWith("/")) pfad += "index.html"
  if (!/^[a-z0-9_\-]+(\/[a-z0-9_\-]+)*\.[a-z0-9]+$/.test(pfad)) throw new NotFoundError("Nicht gefunden.")
  const endung = pfad.slice(pfad.lastIndexOf(".") + 1)
  if (!TYPEN[endung]) throw new NotFoundError("Nicht gefunden.")
  let inhalt = null
  try { inhalt = $os.readFile(`${__hooks}/web/${pfad}`) } catch (_) {}
  if (inhalt === null) throw new NotFoundError("Nicht gefunden.")
  const h = e.response.header()
  // index.html und sw.js immer frisch, alles andere eine Stunde (Dateinamen ändern sich nicht)
  h.set("Cache-Control", endung === "html" || pfad === "sw.js" ? "no-cache" : "max-age=3600")
  h.set("Content-Security-Policy", "default-src 'self'; img-src 'self' blob: data:; style-src 'self' 'unsafe-inline'; script-src 'self'; connect-src 'self'; font-src 'self'; manifest-src 'self'; worker-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'")
  h.set("Referrer-Policy", "no-referrer")
  h.set("X-Content-Type-Options", "nosniff")
  return e.blob(200, TYPEN[endung], inhalt)
})
