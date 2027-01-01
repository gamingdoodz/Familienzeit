// Daten der Web-Oberfläche: Zugang, Abgleich mit dem Server, Entschlüsseln, Termine und Regeln wie in der App.
// Alles liegt nur im Speicher dieser Seite (kein Kalender im Browser-Speicher), der Zugang in localStorage.
"use strict"
;(function () {
  const K = window.FZKrypto

  // ---------- Datum ohne Zeitzonen-Ärger: Tage als "JJJJ-MM-TT" ----------
  const TAG_MS = 86400000
  const zwei = (n) => String(n).padStart(2, "0")
  const T = {
    aus(d) { return d.getFullYear() + "-" + zwei(d.getMonth() + 1) + "-" + zwei(d.getDate()) },
    heute() { return T.aus(new Date()) },
    utc(s) { const [y, m, d] = s.split("-").map(Number); return Date.UTC(y, m - 1, d) },
    ausUtc(ms) { const d = new Date(ms); return d.getUTCFullYear() + "-" + zwei(d.getUTCMonth() + 1) + "-" + zwei(d.getUTCDate()) },
    plus(s, n) { return T.ausUtc(T.utc(s) + n * TAG_MS) },
    diff(a, b) { return Math.round((T.utc(b) - T.utc(a)) / TAG_MS) },
    // 0 = Montag … 6 = Sonntag
    wt(s) { return (new Date(T.utc(s)).getUTCDay() + 6) % 7 },
    datum(s) { const [y, m, d] = s.split("-").map(Number); return new Date(y, m - 1, d) },
    jahr(s) { return +s.slice(0, 4) },
    monat(s) { return +s.slice(5, 7) },
    tagNr(s) { return +s.slice(8, 10) },
    laenge(y, m) { return new Date(Date.UTC(y, m, 0)).getUTCDate() },
    plusMonate(s, n) {
      let y = T.jahr(s), m = T.monat(s) - 1 + n
      y += Math.floor(m / 12); m = ((m % 12) + 12) % 12
      return y + "-" + zwei(m + 1) + "-" + zwei(Math.min(T.tagNr(s), T.laenge(y, m + 1)))
    },
    // wie java.time MONTHS.between für Tage
    monateZwischen(a, b) {
      let n = (T.jahr(b) - T.jahr(a)) * 12 + (T.monat(b) - T.monat(a))
      if (n > 0 && T.tagNr(b) < T.tagNr(a)) n--
      if (n < 0 && T.tagNr(b) > T.tagNr(a)) n++
      return n
    },
    uhr(d) { return zwei(d.getHours()) + ":" + zwei(d.getMinutes()) },
    minuten(hhmm) { const [h, m] = hhmm.split(":").map(Number); return h * 60 + m },
  }
  T.montag = (s, start) => T.plus(s, -((T.wt(s) - (start || 0) + 7) % 7))

  const PRAEFIX_ZUGANG = "fz_zugang"
  const SAMMLUNGEN = [["persons", "p"], ["events", "e"], ["templates", "t"], ["shopping", "s"], ["tasks", "a"], ["task_log", "l"], ["meals", "m"], ["infos", "i"], ["notes", "n"], ["tombstones", "g"]]
  // Gleiche Listen wie Geheimfelder.kt und server/pb_hooks/lib.js
  const TEXT = {
    events: ["title", "location", "note", "geteilt"], templates: ["title", "location", "note", "symbol"], persons: ["name", "symbol"],
    shopping: ["title", "amount", "category", "note"], tasks: ["title"], meals: ["title", "ingredients"], infos: ["title", "phone", "note", "symbol", "frist"], notes: ["title"],
  }
  const BUENDEL = {
    events: { start_at: "", end_at: "", all_day: false, repeat: "", repeat_until: "", skip_dates: null, reminders: null, time_zone: "", countdown: false },
    persons: { birthday: "" },
  }

  // Stufe 2: zweites Bündel (bei Terminen "geheim2", sonst "geheim") und ihr leerer Wert auf dem Server
  const BUENDEL2 = {
    events: { persons: [], brings: "", picks_up: "" },
    templates: { start_time: "", duration_min: 0, all_day: false, persons: [], brings: "", picks_up: "", repeat: "", reminders: null },
    tasks: { persons: [], due: "", repeat: "", mode: "" }, task_log: { person: "", day: "" }, meals: { day: "", slot: "" },
    shopping: {}, infos: {}, notes: { bis: "" },
  }
  const buendel2 = (coll) => (coll === "events" ? "geheim2" : "geheim")

  // Personenfarben wie PersonFarben (hell, dunkel)
  const FARBEN = [["#D32F2F", "#FF8A80"], ["#E65100", "#FFB74D"], ["#B28704", "#FFE082"], ["#2E7D32", "#A5D6A7"], ["#00838F", "#80DEEA"], ["#1565C0", "#90CAF9"], ["#6A1B9A", "#CE93D8"], ["#C2185B", "#F48FB1"], ["#6D4C41", "#BCAAA4"], ["#546E7A", "#B0BEC5"]]
  function farbIndex(hex, id) {
    const w = parseInt(String(hex || "").replace("#", "").slice(0, 6), 16)
    if (isNaN(w)) { let h = 0; for (const c of id) h = (h * 31 + c.charCodeAt(0)) | 0; return ((h % 10) + 10) % 10 }
    let best = 0, min = Infinity
    FARBEN.forEach((f, i) => {
      const c = parseInt(f[0].slice(1), 16)
      const dr = ((c >> 16) & 255) - ((w >> 16) & 255), dg = ((c >> 8) & 255) - ((w >> 8) & 255), db = (c & 255) - (w & 255)
      const a = dr * dr + dg * dg + db * db
      if (a < min) { min = a; best = i }
    })
    return best
  }

  // ---------- Zustand ----------
  const S = {
    zugang: null, token: "", ich: null, familie: "", lage: "frei", stand: {}, roh: {}, schluessel: [], tresorId: "", stufe: 1,
    wartet: false, getrennt: false, gesperrt: false, offline: false, pause: false, zuletzt: 0, ferien: null,
    personen: [], termine: [], vorlagen: [], einkauf: [], aufgaben: [], haken: [], essen: [], infos: [], zettel: [],
  }
  const hoerer = new Set()
  const melden = () => hoerer.forEach((f) => { try { f() } catch (e) { console.error(e) } })

  function zugangLaden() {
    try { S.zugang = JSON.parse(localStorage.getItem(PRAEFIX_ZUGANG) || "null") } catch (_) { S.zugang = null }
    return S.zugang
  }
  function zugangSpeichern(z) { S.zugang = z; localStorage.setItem(PRAEFIX_ZUGANG, JSON.stringify(z)) }

  class Fehler extends Error { constructor(status, text) { super(text || "Fehler " + status); this.status = status } }

  async function roh(methode, pfad, body, ohneToken) {
    let r
    try {
      r = await fetch(pfad, {
        method: methode,
        headers: { ...(body !== undefined ? { "Content-Type": "application/json" } : {}), ...(S.token && !ohneToken ? { Authorization: S.token } : {}) },
        body: body !== undefined ? JSON.stringify(body) : undefined,
        cache: "no-store",
      })
    } catch (e) {
      S.offline = true
      S.pause = false
      throw new Fehler(0, "Keine Verbindung")
    }
    // 502 bis 504: Der Server selbst antwortet nicht (Störung, Update, Pause)
    S.offline = r.status >= 502 && r.status <= 504
    S.pause = S.offline && !!r.headers.get("X-Wartung")
    const text = await r.text()
    let j = {}
    try { j = text ? JSON.parse(text) : {} } catch (_) {}
    if (!r.ok) throw new Fehler(r.status, j.message)
    return { status: r.status, j }
  }

  async function anmelden() {
    const z = S.zugang
    if (!z) throw new Fehler(401, "Nicht verbunden")
    try {
      const { j } = await roh("POST", "/api/collections/users/auth-with-password", { identity: z.email, password: z.passwort }, true)
      S.token = j.token
      S.ich = j.record
      return j.record
    } catch (e) {
      if (e.status === 400 || e.status === 401 || e.status === 404) { S.getrennt = true; melden() }
      throw e
    }
  }

  async function api(methode, pfad, body) {
    if (!S.token) await anmelden()
    try {
      return (await roh(methode, pfad, body)).j
    } catch (e) {
      if (e.status !== 401) throw e
      await anmelden()
      return (await roh(methode, pfad, body)).j
    }
  }

  // ---------- Koppeln ----------
  async function koppelnStarten() {
    const { pub } = await K.schluesselpaar()
    const ua = navigator.userAgent
    const browser = /Edg\//.test(ua) ? "Edge" : /Firefox\//.test(ua) ? "Firefox" : /Chrome\//.test(ua) ? "Chrome" : /Safari\//.test(ua) ? "Safari" : "Browser"
    const system = /Windows/.test(ua) ? "Windows" : /Android/.test(ua) ? "Android" : /iPhone|iPad/.test(ua) ? "iOS" : /Mac OS/.test(ua) ? "Mac" : /Linux/.test(ua) ? "Linux" : ""
    const { j } = await roh("POST", "/api/familienzeit/bildschirm/start", { pub, geraet: browser + (system ? " auf " + system : "") }, true)
    return { ...j, fp: await K.fingerabdruck(pub) }
  }

  /** Einmal nachsehen, ob das Handy verbunden hat. true = fertig. */
  async function koppelnAbholen(k) {
    const { status, j } = await roh("POST", "/api/familienzeit/bildschirm/abholen", { code: k.code, abhol: k.abhol }, true)
    if (status === 202) return false
    zugangSpeichern({ email: j.email, passwort: j.passwort, id: j.id, name: j.name, rolle: j.rolle, familie: j.familie })
    S.getrennt = false
    return true
  }

  async function trennen() {
    try { await api("POST", "/api/familienzeit/bildschirm/trennen", {}) } catch (_) {}
    abmeldenLokal()
  }
  function abmeldenLokal() {
    localStorage.removeItem(PRAEFIX_ZUGANG)
    K.vergessen()
    location.reload()
  }

  // ---------- Entschlüsseln ----------
  async function auf(coll, rec) {
    const aus = { ...rec }
    const pfad = coll + "/" + rec.id + "/"
    for (const f of TEXT[coll] || []) {
      if (K.istVerschluesselt(aus[f])) aus[f] = (await K.oeffnen(S.schluessel, pfad + f, aus[f])) ?? ""
    }
    // erst das alte, dann das zweite Bündel (bei Terminen gilt "geheim2" vor den Kopien in "geheim")
    for (const f of ["geheim", "geheim2"]) {
      const g = aus[f]
      delete aus[f]
      if (!g || !S.schluessel.length) continue
      const text = await K.oeffnen(S.schluessel, pfad + f, g)
      if (text) { try { Object.assign(aus, JSON.parse(text)) } catch (_) {} }
    }
    // Von einer älteren App lesbar geschickt: gilt vor dem Bündel
    for (const f of String(rec.offen || "").split(",")) if (f && f in rec) aus[f] = rec[f]
    delete aus.offen
    if (!aus.updated_by && rec.geaendert) aus.updated_by = (await K.oeffnen(S.schluessel, pfad + "geaendert", rec.geaendert)) ?? ""
    delete aus.geaendert
    return aus
  }

  async function zu(coll, id, felder, neu) {
    if (!S.tresorId) {
      if (S.schluessel.length) throw new Fehler(423, "Schlüssel fehlt noch") // war verschlüsselt: nie lesbar senden
      return felder
    }
    const k = S.schluessel.find((s) => s.id === S.tresorId)
    if (!k) throw new Fehler(423, "Schlüssel fehlt noch")
    const aus = { ...felder }
    const pfad = coll + "/" + id + "/"
    for (const f of TEXT[coll] || []) {
      if (typeof aus[f] === "string" && aus[f] && !K.istVerschluesselt(aus[f])) aus[f] = await K.verschliessen(k.k, pfad + f, aus[f])
    }
    const lokal = S.roh[coll] && S.roh[coll].get(id)
    const sammeln = (namen) => {
      const b = {}
      for (const f of namen) {
        const q = f in felder ? felder : lokal
        if (q && q[f] !== undefined && q[f] !== null) b[f] = q[f]
      }
      return b
    }
    // Stufe 2: Personen, Fälligkeit, Tage und wer eingetragen hat
    const leer2 = S.stufe >= 2 ? BUENDEL2[coll] : null
    const b2 = leer2 ? sammeln(Object.keys(leer2)) : {}
    if (leer2) {
      const von = neu ? S.ich.id : lokal && lokal.created_by
      if (von) b2.created_by = von
    }
    const leer = BUENDEL[coll]
    if (leer && Object.keys(leer).some((f) => f in aus)) {
      aus.geheim = await K.verschliessen(k.k, pfad + "geheim", JSON.stringify({ ...b2, ...sammeln(Object.keys(leer)) }))
      Object.assign(aus, leer)
    }
    if (leer2 && (neu || Object.keys(leer2).some((f) => f in felder))) {
      aus[buendel2(coll)] = await K.verschliessen(k.k, pfad + buendel2(coll), JSON.stringify(b2))
      Object.assign(aus, leer2, { offen: "" })
    }
    if (leer2 && coll === "events") aus.geaendert = await K.verschliessen(k.k, pfad + "geaendert", S.ich.id)
    return aus
  }

  // ---------- Verschlüsselung: Schlüssel holen ----------
  async function tresor(t) {
    // War die Familie schon verschlüsselt, bleibt sie es: Meldet der Server plötzlich etwas anderes, warten statt lesbar senden
    if (!t || !t.id) {
      S.tresorId = ""
      if (S.familie) S.schluessel = await K.familienSchluessel(S.familie)
      if (S.schluessel.length) return false
    }
    if (!t) return true
    const { pub } = await K.schluesselpaar()
    if (t.pub !== pub) { try { await api("PATCH", "/api/collections/users/records/" + S.ich.id, { pub }) } catch (_) {} }
    S.tresorId = t.id || ""
    if (!S.tresorId) { S.schluessel = []; return true }
    const stufe = t.stufe || 1
    const hoeher = stufe > S.stufe
    S.stufe = stufe
    S.schluessel = await K.familienSchluessel(S.familie)
    if (S.schluessel.some((s) => s.id === S.tresorId)) return hoeher ? "neu" : true
    const fp = await K.fingerabdruck(pub)
    for (const m of t.meine || []) {
      if (m.art !== "geraet" || m.fuer !== fp) continue
      const e = await K.auspacken(m.inhalt, S.familie + "/" + S.ich.id)
      if (e && e.id === S.tresorId) {
        await K.merken(S.familie, e)
        S.schluessel = await K.familienSchluessel(S.familie)
        return "neu"
      }
    }
    return false
  }

  // ---------- Abgleich ----------
  let laeuft = null
  function abgleichen() {
    if (!laeuft) laeuft = abgleichenEcht().finally(() => { laeuft = null })
    return laeuft
  }

  async function abgleichenEcht() {
    if (!S.zugang || S.getrennt) return
    for (let runde = 0; runde < 20; runde++) {
      const q = new URLSearchParams({ v: "3" })
      for (const [c, k] of SAMMLUNGEN) if (S.stand[c]) q.set(k, S.stand[c])
      let a
      try {
        a = await api("GET", "/api/familienzeit/abgleich?" + q)
      } catch (e) {
        melden()
        throw e
      }
      S.lage = a.lage || "frei"
      // Gesperrt: Zugang behalten und weiter nachsehen, nach dem Entsperren geht es von selbst weiter
      S.gesperrt = !!(a.ich && a.ich.gesperrt)
      if (S.gesperrt) { S.stand = {}; S.roh = {}; S.familie = ""; aufbauen(); melden(); return }
      if (!a.ich || !a.ich.family) { S.getrennt = true; melden(); return }
      if (S.familie && S.familie !== a.ich.family) { S.stand = {}; S.roh = {} }
      S.familie = a.ich.family
      S.ich = { ...S.ich, role: a.ich.role }
      S.land = a.ich.state || ""
      const t = await tresor(a.tresor)
      if (t === false) { S.wartet = true; S.zuletzt = Date.now(); melden(); return }
      S.wartet = false
      if (t === "neu" && runde === 0 && Object.keys(S.stand).length) { S.stand = {}; S.roh = {}; continue }
      for (const [coll] of SAMMLUNGEN) {
        const liste = a[coll] || []
        if (!liste.length) continue
        if (coll === "tombstones") {
          for (const g of liste) S.roh[g.coll] && S.roh[g.coll].delete(g.record)
        } else {
          const m = S.roh[coll] || (S.roh[coll] = new Map())
          for (const r of liste) m.set(r.id, await auf(coll, r))
        }
        const max = liste.reduce((x, r) => (r.updated > x ? r.updated : x), S.stand[coll] || "")
        S.stand[coll] = max
      }
      // Termine, die seit dem letzten Stand privat wurden: Bildschirme sehen sie nicht mehr
      const verborgen = a.verborgen || []
      if (verborgen.length) {
        const m = S.roh.events
        for (const v of verborgen) m && m.delete(v.id)
        S.stand.events = verborgen.reduce((x, v) => (v.updated > x ? v.updated : x), S.stand.events || "")
      }
      if (!S.stand.tombstones && a.jetzt) S.stand.tombstones = a.jetzt
      if (!a.mehr) break
    }
    aufbauen()
    S.zuletzt = Date.now()
    melden()
    ferienLaden()
  }

  // ---------- Modelle wie in der App ----------
  // Gelöschte Personen herausnehmen (ab Stufe 2 kann der Server das nicht mehr selbst)
  const werte = (c) => {
    const da = S.roh.persons || new Map()
    return Array.from((S.roh[c] || new Map()).values(), (r) => {
      if (c === "persons" || !BUENDEL2[c]) return r
      const j = { ...r }
      if (Array.isArray(j.persons)) j.persons = j.persons.filter((p) => da.has(p))
      for (const f of ["brings", "picks_up", "person"]) if (j[f] && !da.has(j[f])) j[f] = ""
      return j
    })
  }
  const tagVon = (z) => (z ? String(z).slice(0, 10) : null)

  // Geburtstage: „Geboren 2024“ = Beginn der Reihe schrieb die App bis Version 604 von selbst, oft falsch.
  // Gleiche Regel wie in der App (Geburtstage.gelesen und geschrieben): richtige heißen „Geburtsjahr 2024“.
  function jahrZweifelhaft(notiz, beginn, wiederholung) {
    const m = /^Geboren (\d{4})(?:\n|$)/.exec(notiz || "")
    return !!m && wiederholung === "yearly" && T.jahr(beginn) >= 2005 && +m[1] === T.jahr(beginn)
  }

  function termin(j) {
    const s = j.start_at ? new Date(String(j.start_at).replace(" ", "T")) : null
    if (!s || isNaN(s)) return null
    let e = j.end_at ? new Date(String(j.end_at).replace(" ", "T")) : s
    if (isNaN(e) || e < s) e = s
    let beginn, ende, von = null, bis = null
    if (j.all_day) {
      beginn = tagVon(j.start_at)
      ende = tagVon(j.end_at) || beginn
      if (ende < beginn) ende = beginn
    } else {
      beginn = T.aus(s)
      von = T.uhr(s)
      bis = T.uhr(e)
      ende = e > s ? T.aus(new Date(e.getTime() - 1)) : beginn
    }
    return {
      id: j.id, titel: j.title || "", beginn, ende, von, bis,
      personen: (j.persons || []).filter(Boolean), ort: j.location || "", notiz: jahrZweifelhaft(j.note, beginn, j.repeat) ? j.note.replace(/^Geboren \d{4}\n?/, "") : j.note || "",
      bringt: j.brings || "", holt: j.picks_up || "", wiederholung: j.repeat || "", wiederholenBis: tagVon(j.repeat_until),
      ausgelassen: new Set((j.skip_dates || []).map((x) => String(x).slice(0, 10))), erinnerungen: (j.reminders || []).map(Number).filter((x) => !isNaN(x)),
      kopie: /"kopie"\s*:\s*true/.test(j.geteilt || ""), // aus einer anderen Gruppe geteilt: nur ansehen
      countdown: !!j.countdown, geloescht: !!j.deleted_at, zone: j.time_zone || "",
    }
  }

  function aufbauen() {
    S.personen = werte("persons").map((p) => ({
      id: p.id, name: p.name || "", farbe: farbIndex(p.color, p.id), symbol: (p.symbol || "").trim(), geburtstag: tagVon(p.birthday),
      nutzer: p.user || "", sort: p.sort || 0, foto: p.photo || "",
    })).sort((a, b) => a.sort - b.sort || a.name.localeCompare(b.name))
    S.termine = werte("events").map(termin).filter((t) => t && !t.geloescht && t.titel)
    S.vorlagen = werte("templates").map((v) => ({ id: v.id, titel: v.title || "", symbol: v.symbol || "", von: v.start_time || "", dauer: v.duration_min || 60, ganztags: !!v.all_day, personen: v.persons || [], ort: v.location || "", sort: v.sort || 0 })).sort((a, b) => a.sort - b.sort)
    S.einkauf = werte("shopping").map((x) => ({ id: x.id, titel: x.title || "", menge: x.amount || "", notiz: x.note || "", abteilung: x.category || "sonst", erledigt: !!x.done, geaendert: x.updated || "" }))
    S.aufgaben = werte("tasks").map((x) => ({ id: x.id, titel: x.title || "", personen: x.persons || [], tag: x.due || null, takt: x.repeat || "", sterne: x.stars || 0, art: x.mode || "" }))
    S.haken = werte("task_log").map((x) => ({ id: x.id, aufgabe: x.task, person: x.person || "", tag: x.day, sterne: x.stars || 0 }))
    S.essen = werte("meals").map((x) => ({ id: x.id, tag: x.day, slot: x.slot || "mittag", titel: x.title || "", zutaten: x.ingredients || "" }))
    S.zettel = werte("notes").map((x) => ({ id: x.id, text: x.title || "", bis: x.bis || "", von: x.created_by || "", erstellt: x.created || "" }))
      .sort((a, b) => (b.erstellt || "~").localeCompare(a.erstellt || "~"))
    S.infos = werte("infos").map((x) => ({ id: x.id, titel: x.title || "", telefon: x.phone || "", notiz: x.note || "", symbol: x.symbol || "", oben: !!x.pinned }))
  }

  // ---------- Termine an einem Tag (Wiederholungen, Geburtstage) ----------
  function beginntAm(t, tag) {
    if (!t.wiederholung) return tag === t.beginn
    if (tag < t.beginn) return false
    if (t.wiederholenBis && tag > t.wiederholenBis) return false
    if (t.ausgelassen.has(tag)) return false
    const n = T.diff(t.beginn, tag)
    switch (t.wiederholung) {
      case "daily": return true
      case "weekly": return n % 7 === 0
      case "biweekly": return n % 14 === 0
      case "monthly": return T.plusMonate(t.beginn, T.monateZwischen(t.beginn, tag)) === tag
      case "yearly": return T.plusMonate(t.beginn, 12 * (tag.slice(0, 4) - t.beginn.slice(0, 4))) === tag // 29. Februar sonst am 28.
      default: return false
    }
  }
  function vorkommenAm(t, tag) {
    if (!t.wiederholung) return tag >= t.beginn && tag <= t.ende ? t : null
    if (tag < t.beginn) return null
    const dauer = Math.max(0, Math.min(366, T.diff(t.beginn, t.ende)))
    for (let s = T.plus(tag, -dauer); s <= tag; s = T.plus(s, 1)) {
      if (beginntAm(t, s)) return s === t.beginn ? t : { ...t, beginn: s, ende: T.plus(s, dauer), serie: t }
    }
    return null
  }
  function geburtstagIm(p, jahr) {
    if (!p.geburtstag) return null
    const m = T.monat(p.geburtstag)
    return jahr + "-" + zwei(m) + "-" + zwei(Math.min(T.tagNr(p.geburtstag), T.laenge(jahr, m)))
  }
  function geburtstageAm(tag) {
    const aus = []
    for (const p of S.personen) {
      if (!p.geburtstag || geburtstagIm(p, T.jahr(tag)) !== tag || tag <= p.geburtstag) continue
      const alter = T.jahr(tag) - T.jahr(p.geburtstag)
      aus.push({ id: "geburtstag-" + p.id + "-" + T.jahr(tag), titel: p.name + " wird " + alter, beginn: tag, ende: tag, von: null, bis: null, personen: [p.id], geburtstagVon: p.id, alter, erinnerungen: [], ausgelassen: new Set() })
    }
    return aus
  }
  function am(tag) {
    const liste = geburtstageAm(tag)
    for (const t of S.termine) { const v = vorkommenAm(t, tag); if (v) liste.push(v) }
    return liste.sort((a, b) => (!!a.von - !!b.von) || (!a.geburtstagVon - !b.geburtstagVon) || String(a.von || "").localeCompare(String(b.von || "")) || a.titel.localeCompare(b.titel))
  }
  const person = (id) => S.personen.find((p) => p.id === id) || null

  // ---------- Feiertage (wie Feiertage.kt) und Schulferien ----------
  function ostern(j) {
    const a = j % 19, b = Math.floor(j / 100), c = j % 100, d = Math.floor(b / 4), e = b % 4, f = Math.floor((b + 8) / 25), g = Math.floor((b - f + 1) / 3)
    const h = (19 * a + b - d - g + 15) % 30, i = Math.floor(c / 4), k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7, m = Math.floor((a + 11 * h + 22 * l) / 451)
    const mo = Math.floor((h + l - 7 * m + 114) / 31), ta = ((h + l - 7 * m + 114) % 31) + 1
    return j + "-" + zwei(mo) + "-" + zwei(ta)
  }
  const feiertagCache = {}
  function feiertage(jahr, land) {
    const key = jahr + land
    if (feiertagCache[key]) return feiertagCache[key]
    const o = ostern(jahr), d = (m, t) => jahr + "-" + zwei(m) + "-" + zwei(t)
    const L = []
    const f = (tag, name, laender) => L.push([tag, name, laender || null])
    f(d(1, 1), "Neujahr"); f(d(1, 6), "Heilige Drei Könige", ["BW", "BY", "ST"])
    f(d(3, 8), "Internationaler Frauentag", [...(jahr >= 2019 ? ["BE"] : []), ...(jahr >= 2023 ? ["MV"] : [])])
    f(T.plus(o, -2), "Karfreitag"); f(o, "Ostersonntag", ["BB"]); f(T.plus(o, 1), "Ostermontag"); f(d(5, 1), "Tag der Arbeit")
    f(T.plus(o, 39), "Christi Himmelfahrt"); f(T.plus(o, 49), "Pfingstsonntag", ["BB"]); f(T.plus(o, 50), "Pfingstmontag")
    f(T.plus(o, 60), "Fronleichnam", ["BW", "BY", "HE", "NW", "RP", "SL"]); f(d(8, 15), "Mariä Himmelfahrt", ["BY", "SL"])
    if (jahr >= 2019) f(d(9, 20), "Weltkindertag", ["TH"])
    f(d(10, 3), "Tag der Deutschen Einheit")
    f(d(10, 31), "Reformationstag", jahr === 2017 ? null : ["BB", "MV", "SN", "ST", "TH", ...(jahr >= 2018 ? ["HB", "HH", "NI", "SH"] : [])])
    f(d(11, 1), "Allerheiligen", ["BW", "BY", "NW", "RP", "SL"])
    let buss = d(11, 22); while (T.wt(buss) !== 2) buss = T.plus(buss, -1)
    f(buss, "Buß- und Bettag", ["SN"]); f(d(12, 25), "1. Weihnachtstag"); f(d(12, 26), "2. Weihnachtstag")
    if (jahr === 2025) f(d(5, 8), "Tag der Befreiung", ["BE"])
    if (jahr === 2028) f(d(6, 17), "Jahrestag Volksaufstand 1953", ["BE"])
    const aus = {}
    for (const [tag, name, laender] of L) if (laender === null || (land && laender.includes(land))) aus[tag] = name
    return (feiertagCache[key] = aus)
  }
  let ferienGeladen = false
  async function ferienLaden() {
    if (ferienGeladen) return
    ferienGeladen = true
    try {
      const r = await fetch("/api/familienzeit/ferien")
      if (r.ok) { S.ferien = await r.json(); melden() }
    } catch (_) { ferienGeladen = false }
  }
  function besonderes(tag) {
    const fe = feiertage(T.jahr(tag), S.land)[tag]
    let fer = null
    const liste = S.ferien && S.land && S.ferien.laender && S.ferien.laender[S.land]
    if (liste) for (const [von, bis, name] of liste) if (tag >= von && tag <= bis) { fer = name; break }
    return fe || fer ? { feiertag: fe || null, ferien: fer } : null
  }

  // ---------- Schreiben ----------
  const darfSchreiben = () => S.ich && S.ich.role !== "kind"
  function neueId() {
    const z = "abcdefghijklmnopqrstuvwxyz0123456789"
    const b = crypto.getRandomValues(new Uint8Array(15))
    return Array.from(b, (x) => z[x % z.length]).join("")
  }
  async function speichern(coll, id, felder) {
    const neu = !id
    if (neu) id = neueId()
    const koerper = await zu(coll, id, felder, neu)
    const antwort = neu
      ? await api("POST", "/api/collections/" + coll + "/records", { ...koerper, id, family: S.familie })
      : await api("PATCH", "/api/collections/" + coll + "/records/" + id, koerper)
    const m = S.roh[coll] || (S.roh[coll] = new Map())
    m.set(id, await auf(coll, antwort))
    aufbauen()
    melden()
    return id
  }
  async function loeschen(coll, id) {
    try { await api("DELETE", "/api/collections/" + coll + "/records/" + id) } catch (e) { if (e.status !== 404) throw e }
    S.roh[coll] && S.roh[coll].delete(id)
    aufbauen()
    melden()
  }

  /** Server-Felder eines Termins (wie Umwandlung.felder). */
  function terminFelder(t) {
    const zone = Intl.DateTimeFormat().resolvedOptions().timeZone || "Europe/Berlin"
    const text = (d) => d.toISOString().replace("T", " ")
    const j = { title: t.titel.slice(0, 120) }
    if (!t.von) {
      j.all_day = true
      j.start_at = t.beginn + " 00:00:00.000Z"
      j.end_at = (t.ende < t.beginn ? t.beginn : t.ende) + " 00:00:00.000Z"
    } else {
      const [hv, mv] = t.von.split(":").map(Number)
      const s = new Date(T.jahr(t.beginn), T.monat(t.beginn) - 1, T.tagNr(t.beginn), hv, mv)
      const b = t.bis || t.von
      const [hb, mb] = b.split(":").map(Number)
      let e = new Date(T.jahr(t.ende), T.monat(t.ende) - 1, T.tagNr(t.ende), hb, mb)
      if (e <= s && b === "00:00") e = new Date(e.getTime() + TAG_MS)
      j.all_day = false
      j.start_at = text(s)
      j.end_at = text(e > s ? e : s)
    }
    j.time_zone = zone
    j.persons = t.personen || []
    j.brings = t.bringt || ""
    j.picks_up = t.holt || ""
    j.location = (t.ort || "").slice(0, 200)
    j.note = (jahrZweifelhaft(t.notiz, t.beginn, t.wiederholung) ? t.notiz.replace("Geboren", "Geburtsjahr") : t.notiz || "").slice(0, 1000)
    j.repeat = t.wiederholung || ""
    j.repeat_until = t.wiederholenBis ? t.wiederholenBis + " 00:00:00.000Z" : ""
    j.skip_dates = Array.from(t.ausgelassen || []).sort()
    j.reminders = t.erinnerungen || []
    j.countdown = !!t.countdown
    j.deleted_at = ""
    return j
  }

  // ---------- Fotos (verschlüsselt, mit Datei-Token) ----------
  const fotos = new Map()
  let dateiToken = null
  async function foto(p) {
    if (!p.foto) return null
    const key = p.id + "/" + p.foto
    if (fotos.has(key)) return fotos.get(key)
    const v = (async () => {
      try {
        if (!dateiToken || dateiToken.bis < Date.now()) dateiToken = { token: (await api("POST", "/api/files/token")).token, bis: Date.now() + 100000 }
        const r = await fetch("/api/files/persons/" + p.id + "/" + encodeURIComponent(p.foto) + "?token=" + encodeURIComponent(dateiToken.token))
        if (!r.ok) return null
        const bytes = await K.dateiOeffnen(S.schluessel, "persons/" + p.id + "/photo", await r.arrayBuffer())
        return bytes ? URL.createObjectURL(new Blob([bytes], { type: "image/jpeg" })) : null
      } catch (_) {
        return null
      }
    })()
    fotos.set(key, v)
    return v
  }

  window.FZ = {
    T, S, FARBEN, Fehler, zugangLaden, koppelnStarten, koppelnAbholen, trennen, abmeldenLokal, abgleichen, am, geburtstageAm, ostern, vorkommenAm, person,
    besonderes, feiertage, darfSchreiben, speichern, loeschen, terminFelder, foto, neueId,
    aufAenderung(f) { hoerer.add(f); return () => hoerer.delete(f) },
  }
})()
