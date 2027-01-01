// Hilfen für schutz.pb.js (wird mit require geladen, ist selbst kein Hook).
const KB = 1024
const MB = 1024 * KB
const GB = 1024 * MB

const GRENZEN = {
  GAST: 64 * KB, // Anfrage ohne Anmeldung
  KONTO: 3 * MB, // Anfrage mit Anmeldung (Foto bis 2 MB, 50 Termine auf einmal unter 1 MB)
  ABO: 6 * MB, // Kopie für einen Abo-Link (verschlüsselt bis 5 MB)
  GROSS: 512 * KB, GLEICHZEITIG: 3, // große Anfragen brauchen viel Speicher: nur wenige zugleich, der Rest kommt gleich noch mal
  TAG: 300 * MB, // so viel darf ein Internet-Anschluss am Tag hochladen
  FAMILIE: 50 * MB, // Text einer Familie; üblich sind 1 bis 5 MB
  CODES: 30, // so viele falsche Einladungscodes je Internet-Anschluss und Stunde, dann ist Schluss mit Raten
  ZEILE: 300, // Verwaltungsaufwand je Eintrag, grob
  // Platz auf dem Server: frei auf der Platte und eigener Ordner (mit den Sicherungen)
  KNAPP_FREI: 3 * GB, KNAPP_EIGEN: 8 * GB,
  VOLL_FREI: 1.5 * GB, VOLL_EIGEN: 12 * GB,
}

// Was von außen erreichbar ist. Alles andere von PocketBase (Verwaltung, Protokolle, Sicherungen, E-Mail-Versand,
// Dauerverbindungen) nutzt die App nicht und bleibt zu. Neue eigene Wege unter /api/familienzeit/ gehen von selbst.
const OFFEN = [
  /^\/api\/(health|batch|files\/token)\/?$/,
  /^\/api\/familienzeit\//,
  /^\/api\/files\/[a-z][a-z0-9_]*\/[A-Za-z0-9]+\/[^/]+$/,
  /^\/api\/collections\/[a-z][a-z0-9_]*\/records(\/[A-Za-z0-9]+)?\/?$/,
  /^\/api\/collections\/users\/(auth-with-password|auth-refresh)\/?$/,
]
function pfadErlaubt(pfad) {
  if (/^\/_(\/|$)/.test(pfad)) return false
  if (!/^\/api(\/|$)/.test(pfad)) return true
  return OFFEN.some((r) => r.test(pfad))
}

const FAMILIENDATEN = ["persons", "events", "templates", "shopping", "tasks", "task_log", "meals", "infos", "notes", "schluessel", "umfragen", "umfrage_antworten"]
// Länge der Texte eines Eintrags, ohne die ganze Anfrage noch einmal umzuwandeln (spart Speicher)
function textLaenge(record) {
  let n = 0
  for (const f of TEXTFELDER) if (record.collection().fields.getByName(f)) n += record.getString(f).length
  return n
}
const TEXTFELDER = ["title", "name", "location", "note", "ingredients", "geheim", "geheim2", "inhalt", "skip_dates", "geteilt", "frist"]

// Größe der Texte einer Familie, höchstens alle 10 Minuten neu gezählt, dazwischen mitgerechnet
function familienMenge(app, fam) {
  const key = "fz_menge_" + fam
  const alt = app.store().get(key)
  if (alt && Date.now() - alt.t < 600000) return alt
  let n = 0
  for (const name of FAMILIENDATEN) {
    const c = app.findCachedCollectionByNameOrId(name)
    const teile = TEXTFELDER.filter((f) => c.fields.getByName(f)).map((f) => `COALESCE(LENGTH([[${f}]]), 0)`)
    const erg = new DynamicModel({ n: 0 })
    app.db().newQuery(`SELECT COALESCE(SUM(${teile.concat([GRENZEN.ZEILE]).join(" + ")}), 0) AS n FROM {{${name}}} WHERE [[family]] = {:f}`).bind({ f: fam }).one(erg)
    n += erg.n
  }
  const neu = { t: Date.now(), n }
  app.store().set(key, neu)
  return neu
}

// Auffälliges zählen (nur wie oft, ohne Adresse und ohne Inhalt). Wird jede Minute nach pb_data/auffaellig.json
// geschrieben, server/sicherheit.sh wertet es täglich aus.
const ANMELDUNG = /^\/api\/(collections\/users\/auth-with-password|familienzeit\/(geraet\/anmelden|konto-loeschen|code-neu))\/?$/
const melde = (app, art) => app.store().setFunc("fz_auf_" + art, (n) => (n || 0) + 1)

const codeZaehler = (e) => "fz_code_" + new Date().toISOString().slice(0, 13) + "_" + e.realIP()

// ok, knapp (keine neuen Konten und Fotos) oder voll (nichts Neues mehr), eine Minute zwischengespeichert.
// Schützt auch die anderen Dienste auf dem Server: eine volle Platte träfe alle.
function platz(app) {
  const alt = app.store().get("fz_platz")
  if (alt && Date.now() - alt.t < 60000) return alt.wert
  app.store().set("fz_platz", { t: Date.now(), wert: alt ? alt.wert : "ok" }) // nur eine Anfrage misst
  let wert = "ok"
  try {
    const dir = app.dataDir()
    const frei = Number(toString($os.cmd("df", "-Pk", dir).output()).trim().split("\n").pop().trim().split(/\s+/)[3]) * KB
    const eigen = Number(toString($os.cmd("du", "-sk", dir).output()).trim().split(/\s+/)[0]) * KB
    if (frei < GRENZEN.VOLL_FREI || eigen > GRENZEN.VOLL_EIGEN) wert = "voll"
    else if (frei < GRENZEN.KNAPP_FREI || eigen > GRENZEN.KNAPP_EIGEN) wert = "knapp"
    if (wert !== "ok") console.log(`Platz ${wert}: frei ${Math.round(frei / MB)} MB, eigener Ordner ${Math.round(eigen / MB)} MB`)
  } catch (err) {
    console.log("Platz messen:", err)
  }
  app.store().set("fz_platz", { t: Date.now(), wert })
  return wert
}

module.exports = {
  GRENZEN,
  FAMILIENDATEN,
  pfadErlaubt,
  platz,
  melde,

  // Hinter der eigentlichen Anfrage: eine Anmeldung oder ein Code wurde abgelehnt
  abgelehnt(e) {
    if (ANMELDUNG.test(e.request.url.path)) melde(e.app, "anmeldungen")
  },

  // Zähler der letzten 8 Tage sichern
  auffaelligSpeichern(app) {
    const datei = `${app.dataDir()}/auffaellig.json`
    const dazu = {}
    for (const art of ["anmeldungen", "codes", "abruf", "wege"]) {
      app.store().setFunc("fz_auf_" + art, (n) => { if (n) dazu[art] = n; return 0 })
    }
    if (!Object.keys(dazu).length) return
    let tage = {}
    try { tage = JSON.parse(toString($os.readFile(datei))) } catch (_) {}
    const heute = new Date().toISOString().slice(0, 10)
    if (!tage[heute]) tage[heute] = {}
    for (const art of Object.keys(dazu)) tage[heute][art] = (tage[heute][art] || 0) + dazu[art]
    const neu = {}
    for (const t of Object.keys(tage).sort().slice(-8)) neu[t] = tage[t]
    $os.writeFile(datei, JSON.stringify(neu), 0o600)
  },

  // true = große Anfrage, danach grossFertig aufrufen.
  // Jede Anfrage: nur offene Wege, Größe begrenzen, hochgeladene Menge je Anschluss und Tag zählen
  anfrage(e) {
    const r = e.request
    // Browser: immer HTTPS, nichts erraten, nicht in fremde Seiten einbetten, keine Adressen (Abo, Einladung) weitergeben
    const h = e.response.header()
    h.set("Strict-Transport-Security", "max-age=31536000")
    h.set("X-Content-Type-Options", "nosniff")
    h.set("X-Frame-Options", "DENY")
    h.set("Referrer-Policy", "no-referrer")
    h.set("Permissions-Policy", "camera=(), microphone=(), geolocation=(), payment=(), usb=()") // braucht keine unserer Seiten
    // Ohne X-Forwarded-For kommt die Anfrage vom Server selbst (Caddy setzt den Eintrag immer)
    if (r.header.get("X-Forwarded-For") && !pfadErlaubt(r.url.path)) {
      melde(e.app, "wege")
      throw new NotFoundError("Nicht gefunden.")
    }
    const laenge = r.contentLength
    if (laenge === 0) return false
    if (laenge < 0) throw new ApiError(411, "Größe der Anfrage fehlt.")
    if (laenge > (r.url.path === "/api/familienzeit/abo" ? GRENZEN.ABO : GRENZEN.KONTO)) throw new ApiError(413, "Das ist zu groß.")
    // Mit abgelaufener Anmeldung antwortet PocketBase selbst (die App meldet sich dann neu an)
    if (!e.auth && !r.header.get("Authorization") && laenge > GRENZEN.GAST) throw new ApiError(413, "Das ist zu groß.")
    const key = "fz_tag_" + new Date().toISOString().slice(0, 10) + "_" + e.realIP()
    const bisher = Number(e.app.store().get(key) || 0)
    if (bisher > GRENZEN.TAG) throw new TooManyRequestsError("Heute wurde schon sehr viel hochgeladen. Bitte morgen noch mal.")
    e.app.store().set(key, bisher + laenge)
    if (laenge < GRENZEN.GROSS) return false
    let frei = false
    e.app.store().setFunc("fz_gross", (n) => {
      frei = (n || 0) < GRENZEN.GLEICHZEITIG
      return (n || 0) + (frei ? 1 : 0)
    })
    if (!frei) throw new ApiError(503, "Gerade ist viel los. Bitte gleich noch mal.")
    return true
  },
  grossFertig(app) {
    app.store().setFunc("fz_gross", (n) => Math.max(0, (n || 0) - 1))
  },

  // Einladungscodes raten: vor dem Nachsehen prüfen, danach falsche zählen. Benutzte und abgelaufene Codes zählen nicht,
  // die tippt man versehentlich.
  codePruefen(e) {
    if (Number(e.app.store().get(codeZaehler(e)) || 0) >= GRENZEN.CODES) throw new TooManyRequestsError("Zu viele falsche Codes. Bitte in einer Stunde noch mal.")
  },
  codeFalsch(e, code) {
    if (e.app.countRecords("invites", $dbx.hashExp({ code })) > 0) return
    e.app.store().setFunc(codeZaehler(e), (n) => (n || 0) + 1)
    melde(e.app, "codes")
  },

  // Zähler von gestern weg
  aufraeumen(app) {
    const heute = "fz_tag_" + new Date().toISOString().slice(0, 10)
    const stunde = "fz_code_" + new Date().toISOString().slice(0, 13)
    const alle = app.store().getAll()
    for (const k of Object.keys(alle)) {
      if ((k.indexOf("fz_tag_") === 0 && k.indexOf(heute) !== 0) || (k.indexOf("fz_code_") === 0 && k.indexOf(stunde) !== 0) || k.indexOf("fz_menge_") === 0) app.store().remove(k)
    }
  },

  // Neuer oder geänderter Eintrag: passt er noch in den Platz der Familie und des Servers?
  // 507: die App behält die Änderung und versucht es später wieder, es geht nichts verloren.
  eintrag(e, neu) {
    const app = $app // nicht e.app: im Stapel wäre das die offene Transaktion
    const laenge = textLaenge(e.record) - (neu ? 0 : textLaenge(e.record.original())) // was dazukommt
    if (!neu && laenge < 2 * KB) return // Kleines ändern und Aufräumen geht immer
    if (neu && platz(app) === "voll") throw new ApiError(507, "Der Server ist gerade voll. Bitte später noch mal.")
    const fam = e.record.getString("family")
    if (!fam) return
    const menge = familienMenge(e.app, fam)
    if (menge.n > GRENZEN.FAMILIE) throw new ApiError(507, "Der Kalender dieser Familie ist voll. Bitte Altes löschen.")
    app.store().set("fz_menge_" + fam, { t: menge.t, n: menge.n + laenge + (neu ? GRENZEN.ZEILE : 0) })
  },
}
