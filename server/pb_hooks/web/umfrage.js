// „Wer kommt?“ für Gäste: Zu- und Absagen und Abstimmen ohne App und ohne Konto.
// Adresse: https://…/u#GEHEIMNIS. Der Teil hinter dem # bleibt im Browser. Daraus entstehen (gleich in daten/Umfrage.kt):
// - Kennung = SHA-256("FamilienZeit-Umfrage-Kennung:" + Geheimnis): damit fragt die Seite den Server.
// - Schlüssel = SHA-256("FamilienZeit-Umfrage-Schluessel:" + Geheimnis): öffnet und verschließt alles (AES-256-GCM).
// Text aus der Umfrage nur über textContent in die Seite, nie als HTML.
"use strict"
;(function () {
  const seite = document.getElementById("seite")
  const sub = window.crypto && crypto.subtle
  const te = new TextEncoder()
  const ZEICHEN = "abcdefghijklmnopqrstuvwxyz0123456789"

  const sha = async (text) => new Uint8Array(await sub.digest("SHA-256", te.encode(text)))
  const hex = (b) => Array.from(b, (x) => x.toString(16).padStart(2, "0")).join("")
  const zufall = (n) => {
    let s = ""
    while (s.length < n) for (const x of crypto.getRandomValues(new Uint8Array(n))) if (x < 252 && s.length < n) s += ZEICHEN[x % 36]
    return s
  }
  async function auf(k, aad, wert) {
    if (!String(wert).startsWith("fz1:")) return null
    try {
      const b = Uint8Array.from(atob(wert.slice(4)), (c) => c.charCodeAt(0))
      const klar = await sub.decrypt({ name: "AES-GCM", iv: b.subarray(0, 12), additionalData: te.encode(aad) }, k, b.subarray(12))
      return JSON.parse(new TextDecoder().decode(klar))
    } catch (_) { return null }
  }
  async function zu(k, aad, objekt) {
    const iv = crypto.getRandomValues(new Uint8Array(12))
    const c = new Uint8Array(await sub.encrypt({ name: "AES-GCM", iv, additionalData: te.encode(aad) }, k, te.encode(JSON.stringify(objekt))))
    return "fz1:" + btoa(String.fromCharCode(...iv, ...c)).replace(/=+$/, "")
  }

  // ---------- kleine Helfer für die Seite ----------
  function el(art, klasse, text, eigenschaften) {
    const e = document.createElement(art)
    if (klasse) e.className = klasse
    if (text != null) e.textContent = text
    if (eigenschaften) for (const k in eigenschaften) k in e ? (e[k] = eigenschaften[k]) : e.setAttribute(k, eigenschaften[k])
    return e
  }
  const zeige = (...teile) => seite.replaceChildren(...teile.filter(Boolean))
  function meldung(titel, text, knopf) {
    const k = el("div", "karte")
    k.append(el("h2", "", titel), el("p", "", text))
    if (knopf) k.append(knopf)
    zeige(k)
  }
  const nochmal = () => el("button", "knopf", "Noch mal versuchen", { type: "button", onclick: () => location.reload() })
  const kurz = (t, n) => String(t == null ? "" : t).replace(/[\u0000-\u001f\u007f-\u009f\u200b-\u200f\u202a-\u202e\u2066-\u2069]+/g, " ").trim().slice(0, n)
  const lager = {
    lesen(k) { try { return JSON.parse(localStorage.getItem(k)) } catch (_) { return null } },
    merken(k, w) { try { localStorage.setItem(k, JSON.stringify(w)) } catch (_) {} },
    weg(k) { try { localStorage.removeItem(k) } catch (_) {} },
  }

  async function anfrage(pfad, inhalt) {
    let r
    try {
      r = await fetch(pfad, inhalt ? { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(inhalt) } : { cache: "no-store" })
    } catch (_) { throw new Error("Kein Internet.") }
    const j = await r.json().catch(() => ({}))
    if (r.ok) return j
    const f = new Error(r.status === 429 ? "Gerade ist viel los. Bitte in einer Minute noch mal." : r.status >= 500 ? "Das geht gerade nicht. Versuch es später noch einmal." : j.message || "Das hat nicht geklappt.")
    f.status = r.status
    throw f
  }

  const WORTE = { ja: "Kommt", vielleicht: "Vielleicht", nein: "Kommt nicht" }
  const ANONYM_AB = 3 // gleich in umfrage.js des Servers und daten/Umfrage.kt
  const anzahlVon = (a) => Math.min(20, Math.max(1, Math.round(Number(a.anzahl)) || 1))

  let geheimnis, pfad, k, u, daten, meine, merkname

  async function start() {
    geheimnis = location.hash.slice(1)
    if (!/^[a-z0-9]{26,64}$/.test(geheimnis)) return meldung("Der Link ist nicht vollständig", "Bitte tippe noch einmal auf den ganzen Link in der Nachricht.")
    if (!sub) return meldung("Dieser Browser ist zu alt", "Bitte öffne den Link in einem aktuellen Browser.")
    const kennung = hex(await sha("FamilienZeit-Umfrage-Kennung:" + geheimnis))
    k = await sub.importKey("raw", await sha("FamilienZeit-Umfrage-Schluessel:" + geheimnis), "AES-GCM", false, ["encrypt", "decrypt"])
    pfad = "/api/familienzeit/umfrage/" + kennung
    merkname = "fz_umfrage_" + kennung.slice(0, 24)
    try { u = await anfrage(pfad) } catch (f) {
      if (f.status === 404) { lager.weg(merkname); return meldung("Dieser Link gilt nicht mehr", "Der Termin ist vorbei oder die Familie hat den Link abgeschaltet.") }
      return meldung("Gerade nicht erreichbar", f.message, nochmal())
    }
    daten = await auf(k, "umfragen/" + u.id + "/inhalt", u.inhalt)
    if (!daten) return meldung("Der Link ist nicht vollständig", "Bitte tippe noch einmal auf den ganzen Link in der Nachricht.")
    if (daten.schluss && Date.parse(daten.schluss) <= Date.now()) u.beendet = true
    daten.optionen = Array.isArray(daten.optionen) ? daten.optionen : []
    meine = lager.lesen(merkname) || { schein: zufall(32), antwort: null }
    document.title = kurz(daten.titel || daten.frage, 80) + " · FamilienZeit"
    await antwortenLesen()
    zeichnen(!meine.antwort)
  }

  async function antwortenLesen() {
    const alle = await Promise.all((u.antworten || []).map((a) => auf(k, "umfragen/" + u.id + "/antwort", a)))
    daten.andere = alle.filter((a) => a && typeof a === "object")
  }

  function kopf() {
    const von = kurz(daten.von, 40)
    const istZusage = daten.art === "zusage"
    return [
      el("p", "von", istZusage ? (von ? von + " lädt dich ein" : "Du bist eingeladen") : von ? von + " fragt" : "Eine Frage an dich"),
      el("h1", "", kurz(daten.titel || daten.frage, 200)),
      daten.wann ? el("p", "wann", kurz(daten.wann, 200)) : null,
      daten.ort ? el("p", "wo", kurz(daten.ort, 300)) : null,
    ]
  }

  function fuss() {
    const p = el("p", "klein")
    const bis = new Date(String(u.bis).replace(" ", "T"))
    p.append(
      daten.anonym ? "Anonym: Deine Stimme wird ohne Namen gespeichert. " + (u.zeigen ? "Das Ergebnis sehen die Familie und alle, die diesen Link haben. " : "Das Ergebnis sieht nur die Familie. ") :
      u.zeigen ? "Deine Antwort sehen die Familie und alle, die diesen Link haben. " : "Deine Antwort sieht nur die Familie. ",
      "Dein Browser verschlüsselt sie, der Server kann sie nicht lesen. ",
      isNaN(bis) ? "" : "Spätestens am " + bis.toLocaleDateString("de-DE", { day: "numeric", month: "long", year: "numeric" }) + " wird alles gelöscht. ",
    )
    p.append(el("a", "", "Datenschutz", { href: "/datenschutz" }), " · ", el("a", "", "Impressum", { href: "/impressum" }))
    return p
  }

  function zeichnen(bearbeiten) {
    const teile = kopf()
    if (u.beendet) teile.push(karte("Beendet", "Hier kann man nicht mehr antworten.", meine.antwort ? [zurueckziehen()] : []))
    else teile.push(bearbeiten ? formular() : danke())
    if (u.zeigen && (!bearbeiten || u.beendet)) teile.push(ergebnis())
    teile.push(fuss())
    zeige(...teile)
  }
  function karte(titel, text, mehr) {
    const c = el("div", "karte")
    c.append(el("h2", "", titel))
    if (text) c.append(el("p", "", text))
    c.append(...(mehr || []))
    return c
  }

  function formular() {
    const c = el("form", "karte", null, { noValidate: true })
    const alt = meine.antwort || {}
    const istZusage = daten.art === "zusage"
    const mehrere = !istZusage && daten.mehrere === true
    const moeglich = istZusage ? [["ja", "Ich komme"], ["vielleicht", "Vielleicht"], ["nein", "Ich kann nicht"]] : daten.optionen.map((o) => [String(o.id), kurz(o.text, 100)])
    const gewaehlt = new Set(istZusage ? [alt.wert].filter(Boolean) : (alt.wahl || []).filter((id) => moeglich.some((m) => m[0] === id)))
    let anzahl = anzahlVon(alt)

    c.append(el("h2", "", istZusage ? "Kommst du?" : daten.titel ? kurz(daten.frage, 200) : "Deine Wahl", { id: "frage" }))
    if (mehrere) c.append(el("p", "", "Du kannst mehreres ankreuzen."))
    if (daten.schluss) c.append(el("p", "", "Antworten bis " + new Date(Date.parse(daten.schluss) - 1000).toLocaleDateString("de-DE", { weekday: "long", day: "numeric", month: "long" }) + "."))
    const gruppe = el("div", "antworten", null, { role: mehrere ? "group" : "radiogroup", "aria-labelledby": "frage" })
    const knoepfe = moeglich.map(([id, text]) => {
      const b = el("button", "wahl" + (mehrere ? " kasten" : ""), null, { type: "button", role: mehrere ? "checkbox" : "radio" })
      b.append(el("span", "", text))
      b.onclick = () => {
        if (mehrere) gewaehlt.has(id) ? gewaehlt.delete(id) : gewaehlt.add(id)
        else { gewaehlt.clear(); gewaehlt.add(id) }
        stand()
      }
      gruppe.append(b)
      const o = istZusage ? null : daten.optionen.find((x) => String(x.id) === id)
      if (o && o.ort) gruppe.append(el("a", "karte-link", "Auf der Karte ansehen", { href: "https://www.openstreetmap.org/search?query=" + encodeURIComponent(kurz(o.text, 100)), target: "_blank", rel: "noopener noreferrer", "aria-label": kurz(o.text, 100) + " auf der Karte ansehen" }))
      return [id, b]
    })
    c.append(gruppe)

    // Wie viele kommen: nur bei Zusage
    const wieviele = el("div")
    const zahl = el("b", "", String(anzahl), { "aria-live": "polite" })
    const zeile = el("div", "zahl")
    const drehen = (d) => () => { anzahl = Math.min(20, Math.max(1, anzahl + d)); zahl.textContent = String(anzahl) }
    zeile.append(
      el("button", "", "−", { type: "button", "aria-label": "Eine Person weniger", onclick: drehen(-1) }), zahl,
      el("button", "", "+", { type: "button", "aria-label": "Eine Person mehr", onclick: drehen(1) }),
    )
    wieviele.append(el("label", "", "Wie viele seid ihr?"), zeile)
    if (istZusage) c.append(wieviele)

    const name = el("input", "", null, { id: "name", maxLength: 40, autocomplete: "name", value: alt.name || "" })
    if (daten.anonym) c.append(el("p", "", "Anonym: Niemand sieht, wer was gewählt hat."))
    else c.append(el("label", "", "Dein Name", { htmlFor: "name" }), name)
    let nachricht = null
    if (istZusage) {
      const l = el("label", "", "Nachricht ", { htmlFor: "nachricht" })
      l.append(el("small", "", "(wenn du magst)"))
      nachricht = el("textarea", "", null, { id: "nachricht", maxLength: 200, value: alt.nachricht || "" })
      c.append(l, nachricht)
    }
    const fehler = el("p", "fehler", "", { role: "alert", hidden: true })
    const senden = el("button", "knopf", "Antwort senden", { type: "submit" })
    c.append(fehler, senden)
    if (meine.antwort) c.append(el("button", "neben", "Abbrechen", { type: "button", onclick: () => zeichnen(false) }))

    function stand() {
      for (const [id, b] of knoepfe) b.setAttribute("aria-checked", String(gewaehlt.has(id)))
      wieviele.hidden = !gewaehlt.has("ja")
      fehler.hidden = true
    }
    const sage = (t) => { fehler.textContent = t; fehler.hidden = false }
    stand()
    c.onsubmit = async (ev) => {
      ev.preventDefault()
      const n = kurz(name.value, 40)
      if (!gewaehlt.size) return sage(istZusage ? "Tippe oben an, ob du kommst." : "Tippe oben an, was dir passt.")
      if (!n && !daten.anonym) { sage("Schreib noch deinen Namen dazu."); name.focus(); return }
      const antwort = { name: daten.anonym ? "" : n }
      if (istZusage) {
        antwort.wert = [...gewaehlt][0]
        if (antwort.wert === "ja") antwort.anzahl = anzahl
        const text = kurz(nachricht.value, 200)
        if (text) antwort.nachricht = text
      } else antwort.wahl = [...gewaehlt]
      senden.disabled = true
      try {
        // Schein zuerst merken: geht die Antwort des Servers verloren, ändert der nächste Versuch dieselbe Antwort
        lager.merken(merkname, meine)
        await anfrage(pfad, { schein: meine.schein, inhalt: await zu(k, "umfragen/" + u.id + "/antwort", antwort) })
        meine.antwort = antwort
        lager.merken(merkname, meine)
        await auffrischen()
        zeichnen(false)
        scrollTo(0, 0)
      } catch (f) {
        senden.disabled = false
        sage(f.message)
      }
    }
    return c
  }

  async function auffrischen() {
    try { u = await anfrage(pfad); if (daten.schluss && Date.parse(daten.schluss) <= Date.now()) u.beendet = true; await antwortenLesen() } catch (_) {}
  }

  function danke() {
    const a = meine.antwort
    let text
    if (daten.art === "zusage") {
      const n = anzahlVon(a)
      text = a.wert === "ja" ? (n > 1 ? "Ihr kommt mit " + n + " Personen." : "Du kommst.") : a.wert === "nein" ? "Du kannst nicht kommen." : "Du kommst vielleicht."
    } else {
      const texte = daten.optionen.filter((o) => (a.wahl || []).includes(String(o.id))).map((o) => kurz(o.text, 100))
      text = "Deine Wahl: " + texte.join(", ")
    }
    const c = karte(a.name ? "Danke, " + a.name + "!" : "Danke!", text)
    if (daten.art === "zusage" && a.wert !== "nein" && daten.beginn) {
      c.append(el("button", "neben rand", "In meinen Kalender", { type: "button", onclick: kalenderdatei }))
    }
    c.append(el("button", "neben", "Antwort ändern", { type: "button", onclick: () => zeichnen(true) }), zurueckziehen())
    return c
  }

  function zurueckziehen() {
    const b = el("button", "neben", "Antwort löschen", { type: "button" })
    b.onclick = async () => {
      b.disabled = true
      try {
        await anfrage(pfad, { schein: meine.schein, inhalt: "" })
        lager.weg(merkname)
        meine = { schein: zufall(32), antwort: null }
        await auffrischen()
        zeichnen(true)
      } catch (f) { b.disabled = false; b.textContent = f.message }
    }
    return b
  }

  function ergebnis() {
    const c = el("div", "karte")
    const andere = daten.andere
    if (daten.art === "zusage") {
      const koepfe = andere.filter((a) => a.wert === "ja").reduce((n, a) => n + anzahlVon(a), 0)
      c.append(el("h2", "", koepfe === 1 ? "1 Person kommt" : koepfe + " Personen kommen"))
      const l = el("ul", "liste")
      for (const w of ["ja", "vielleicht", "nein"]) for (const a of andere.filter((x) => x.wert === w)) {
        const li = el("li")
        const n = anzahlVon(a)
        li.append(el("b", "", kurz(a.name, 40) || "Ohne Namen"), el("span", "", w === "ja" && n > 1 ? "Kommt, " + n + " Personen" : WORTE[w]))
        l.append(li)
      }
      c.append(l)
    } else if (daten.anonym && andere.length < ANONYM_AB) {
      const n = Number(u.stimmen) || 0
      c.append(el("h2", "", n === 1 ? "Bisher 1 Stimme" : "Bisher " + n + " Stimmen"), el("p", "", "Das Ergebnis erscheint ab " + ANONYM_AB + " Stimmen, damit es anonym bleibt."))
    } else {
      c.append(el("h2", "", andere.length === 1 ? "Bisher 1 Antwort" : "Bisher " + andere.length + " Antworten"))
      for (const o of daten.optionen) {
        const wer = andere.filter((a) => Array.isArray(a.wahl) && a.wahl.map(String).includes(String(o.id)))
        const b = el("div", "balken")
        const z = el("div")
        z.append(el("span", "", kurz(o.text, 100)), el("span", "", String(wer.length)))
        const i = el("i")
        i.style.setProperty("--teil", String(andere.length ? wer.length / andere.length : 0))
        b.append(z, i, el("small", "", daten.anonym ? "" : wer.map((a) => kurz(a.name, 40)).join(", ")))
        c.append(b)
      }
    }
    return c
  }

  // Kalendereintrag für den Gast, entsteht nur im Browser
  function kalenderdatei() {
    const t = (s) => kurz(s, 300).replace(/([\\;,])/g, "\\$1")
    const zeit = (w) => (daten.ganz ? ";VALUE=DATE:" + String(w).replace(/[^0-9]/g, "").slice(0, 8) : ":" + new Date(w).toISOString().replace(/[-:]|\.\d+/g, ""))
    const zeilen = [
      "BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//FamilienZeit//DE", "BEGIN:VEVENT", "UID:" + u.id + "@familienzeit",
      "DTSTAMP:" + new Date().toISOString().replace(/[-:]|\.\d+/g, ""), "DTSTART" + zeit(daten.beginn),
      daten.ende ? "DTEND" + zeit(daten.ende) : "", "SUMMARY:" + t(daten.titel), daten.ort ? "LOCATION:" + t(daten.ort) : "", "END:VEVENT", "END:VCALENDAR", "",
    ].filter((z, i, a) => z || i === a.length - 1)
    const a = el("a", "", "", { href: URL.createObjectURL(new Blob([zeilen.join("\r\n")], { type: "text/calendar" })), download: "Termin.ics" })
    document.body.append(a)
    a.click()
    a.remove()
    setTimeout(() => URL.revokeObjectURL(a.href), 60000)
  }

  addEventListener("hashchange", () => location.reload())
  start().catch(() => meldung("Das hat nicht geklappt", "Bitte versuche es noch einmal.", nochmal()))
})()
