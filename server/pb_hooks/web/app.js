// Oberfläche der Web-Ansicht: Koppeln, Kalender (Tag, Woche, Monat, Planer, Agenda), Einkauf, Aufgaben, Essen,
// Kinderansicht, Wandansicht, Erinnerungen. Ohne Bibliothek: HTML-Text mit Escaping, Klicks über data-a.
"use strict"
;(function () {
  const { T, S } = FZ
  const SY = window.FZ_SYMBOLE
  const $ = (s, el) => (el || document).querySelector(s)
  const e = (t) => String(t == null ? "" : t).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c])
  const WT = ["Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"]
  const WT_LANG = ["Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag"]
  const MONATE = ["Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"]
  const ANSICHTEN = [["tag", "Tag", "Tag"], ["woche", "Woche", "Woche"], ["monat", "Monat", "Monat"], ["planer", "Planer", "Planer"], ["agenda", "Agenda", "Agenda"]]
  const SLOTS = [["frueh", "Frühstück", "Sonne"], ["mittag", "Mittag", "Essen"], ["abend", "Abend", "Mond"]]
  const ABTEILUNGEN = [["obst", "Obst und Gemüse", "🥦"], ["brot", "Brot und Backwaren", "🥖"], ["kuehl", "Kühlregal", "🧀"], ["fleisch", "Fleisch und Fisch", "🍗"], ["vorrat", "Vorrat", "🍝"], ["tk", "Tiefkühl", "🧊"], ["suess", "Süßes und Knabbern", "🍫"], ["getraenke", "Getränke", "🧃"], ["baby", "Baby und Kind", "🍼"], ["drogerie", "Drogerie", "🧴"], ["haushalt", "Haushalt", "🧽"], ["sonst", "Sonstiges", "🛒"]]
  const WIEDERHOLUNG = [["", "Nicht wiederholen"], ["daily", "Täglich"], ["weekly", "Wöchentlich"], ["biweekly", "Alle 2 Wochen"], ["monthly", "Monatlich"], ["yearly", "Jährlich"]]
  const ERINNERUNG = [["", "Keine"], ["0", "Zum Beginn"], ["10", "10 Minuten vorher"], ["15", "15 Minuten vorher"], ["30", "30 Minuten vorher"], ["60", "1 Stunde vorher"], ["120", "2 Stunden vorher"], ["1440", "1 Tag vorher"]]

  // ---------- Einstellungen dieses Bildschirms ----------
  const E = Object.assign({ design: "sonnig", darstellung: "auto", erinnern: false, ton: true, start: "kalender", ansicht: "woche", schrift: 1, wochenstart: 0, wandKinder: false }, JSON.parse(localStorage.getItem("fz_web") || "{}"))
  const merkeE = () => localStorage.setItem("fz_web", JSON.stringify(E))

  // ---------- Zustand der Oberfläche ----------
  const U = {
    bereich: location.hash === "#wand" ? "wand" : location.hash === "#kinder" ? "kinder" : E.start,
    ansicht: E.ansicht, tag: T.heute(), monatTag: T.heute(), dialog: null, kinderPerson: "", aufgabenPerson: "",
  }

  // ---------- Symbole ----------
  const OHNE_FLECK = new Set(["plus", "check", "x"])
  function sym(name, extra) {
    const ph = SY.bedien[name] || SY.emoji[String(name || "").replace(/\uFE0F/g, "")] || SY.ersatz
    // Plus, Haken, Kreuz: ohne helles Quadrat dahinter (wirkte wie ein Fleck), nur der Strich
    const pfade = (SY.icons[ph] || SY.icons[SY.ersatz]).filter(([, a]) => a >= 1 || !OHNE_FLECK.has(ph))
    return `<svg class="sym ${extra || ""}" viewBox="0 0 256 256" fill="currentColor" aria-hidden="true">${pfade.map(([d, a]) => `<path d="${d}"${a < 1 ? ` opacity="${a}"` : ""}/>`).join("")}</svg>`
  }
  const normal = (s) => String(s).toLowerCase().replace(/ä/g, "ae").replace(/ö/g, "oe").replace(/ü/g, "ue").replace(/ß/g, "ss")
  function bildFuer(t) {
    if (t.geburtstagVon) return "🎂"
    const em = Array.from(t.titel).find((c) => SY.emoji[c.replace(/\uFE0F/g, "")])
    if (em) return em
    const v = S.vorlagen.find((x) => x.titel.trim().toLowerCase() === t.titel.trim().toLowerCase() && x.symbol)
    if (v) return v.symbol
    const s = t.titel.toLowerCase().replace(/[^\p{L}\p{N} ]/gu, " ").replace(/\s+/g, " ").trim()
    const w = s.split(" ")
    const st = SY.stichwoerter
    return (st.find(([k]) => w.includes(k)) || st.find(([k]) => k.length >= 4 && s.includes(k)) || st.find(([k]) => w.some((x) => x.startsWith(k))) || [0, "⭐"])[1]
  }
  const ohneEmoji = (t) => t.replace(/[\p{Extended_Pictographic}\uFE0F\u200D]/gu, "").replace(/\s+/g, " ").trim() || t

  // ---------- Personen ----------
  const dunkel = () => document.documentElement.classList.contains("dunkel")
  const farbe = (p) => (p ? FZ.FARBEN[p.farbe][dunkel() ? 1 : 0] : "var(--familie)")
  function bild(p, gross) {
    if (!p) return ""
    const mensch = !p.symbol || SY.menschen.includes(p.symbol)
    const innen = mensch ? e(p.name.trim().slice(0, 1).toUpperCase() || "?") : sym(p.symbol)
    return `<span class="bild" style="--f:${farbe(p)}${gross ? ";font-size:" + gross : ""}" data-foto="${p.foto ? e(p.id) : ""}" title="${e(p.name)}">${innen}</span>`
  }
  function terminFarbe(t) {
    if (t.geburtstagVon) return "var(--akzent)"
    const p = t.personen.length ? FZ.person(t.personen[0]) : null
    return p ? farbe(p) : "var(--familie)"
  }
  function fotosNachladen(wurzel) {
    for (const el of (wurzel || document).querySelectorAll("[data-foto]:not([data-foto=''])")) {
      const p = FZ.person(el.dataset.foto)
      el.dataset.foto = ""
      if (p) FZ.foto(p).then((url) => { if (url) el.innerHTML = `<img alt="" src="${url}">` })
    }
  }

  // ---------- Termin-Texte ----------
  const datumLang = (s) => WT_LANG[T.wt(s)] + ", " + T.tagNr(s) + ". " + MONATE[T.monat(s) - 1]
  const datumKurz = (s) => WT[T.wt(s)] + " " + T.tagNr(s) + "." + T.monat(s) + "."
  function zeitText(t) {
    if (!t.von) return t.ende > t.beginn ? "bis " + datumKurz(t.ende) : "Ganztägig"
    return t.von + (t.bis && t.bis !== t.von ? "–" + (t.bis === "00:00" ? "24:00" : t.bis) : "")
  }
  function vorbei(t, tag) {
    const heute = T.heute()
    if (t.ende < heute) return true
    if (tag && tag < heute) return true
    if (tag === heute && t.von && t.bis && t.ende === heute && t.bis !== "00:00") return T.minuten(t.bis) < new Date().getHours() * 60 + new Date().getMinutes()
    return false
  }
  function pille(t, tag, opt) {
    opt = opt || {}
    const leute = t.personen.map(FZ.person).filter(Boolean)
    const klasse = ["pille", t.von ? "" : "ganz", t.geburtstagVon ? "geb" : "", vorbei(t, tag) ? "vorbei" : ""].join(" ")
    const beschreibung = `${t.titel}, ${zeitText(t)}${leute.length ? ", " + leute.map((p) => p.name).join(", ") : ""}`
    return `<button class="${klasse}" style="--f:${terminFarbe(t)};${opt.stil || ""}" data-a="termin" data-id="${e(t.geburtstagVon ? "" : (t.serie || t).id)}" data-tag="${e(tag || t.beginn)}" aria-label="${e(beschreibung)}">
      ${opt.symbol ? sym(bildFuer(t), "bildsym") : ""}
      <span class="pk">${t.von && !opt.ohneZeit ? `<span class="zeit">${e(t.von)}<span class="bis">${t.bis && t.bis !== t.von ? "–" + e(t.bis === "00:00" ? "24:00" : t.bis) : ""}</span></span> ` : !t.von && !opt.ohneZeit ? '<span class="zeit ganztags-text">Ganztags</span>' : ""}<span class="was">${e(t.titel)}</span>${opt.ort && t.ort ? `<span class="wo">${e(t.ort)}</span>` : ""}</span>
      ${leute.length && !opt.ohneBilder ? `<span class="bilder">${leute.slice(0, 3).map((p) => bild(p)).join("")}</span>` : ""}
    </button>`
  }
  function schilder(tag) {
    const b = FZ.besonderes(tag)
    if (!b) return ""
    return (b.feiertag ? `<span class="schild">${e(b.feiertag)}</span>` : "") + (b.ferien ? `<span class="schild ferien">${e(b.ferien)}</span>` : "")
  }

  // ---------- Grundgerüst ----------
  // Designs wie in der App (Einstellungen > Design und Aussehen)
  const DESIGNS = [["sonnig", "Sonnig – fröhlich und warm"], ["ruhig", "Ruhig – sanftes Grün"], ["bunt", "Bunt – kräftig, für Kinder"], ["klar", "Klar – schlicht und elegant"],
    ["jahreszeit", "Wechselt mit Jahreszeit und Festen"]]
  const JAHRESZEITEN = [["fruehling", "Frühling"], ["sommer", "Sommer"], ["herbst", "Herbst"], ["winter", "Winter"]]
  const FESTE = [["geburtstag", "Geburtstag"], ["karneval", "Karneval"], ["valentinstag", "Valentinstag"], ["ostern", "Ostern"], ["halloween", "Halloween"], ["weihnachten", "Weihnachten"], ["silvester", "Silvester"]]
  const ALLE_DESIGNS = [...DESIGNS, ...JAHRESZEITEN, ...FESTE]
  // Wie in der App (Jahreszeit.am): Geburtstag in der Familie, dann das kürzere Fest, sonst ganze Monate
  function jahreszeit(tag = T.heute()) {
    if (FZ.geburtstageAm(tag).length) return "geburtstag"
    const o = FZ.ostern(T.jahr(tag)), md = tag.slice(5)
    const zwischen = (von, bis) => tag >= T.plus(o, von) && tag <= T.plus(o, bis)
    if (md >= "12-30" || md === "01-01") return "silvester"
    if (md >= "12-01" || md <= "01-06") return "weihnachten"
    if (md === "02-13" || md === "02-14") return "valentinstag"
    if (zwischen(-52, -47)) return "karneval"
    if (zwischen(-13, 1)) return "ostern"
    if (md >= "10-25" && md <= "10-31") return "halloween"
    const m = T.monat(tag)
    return m <= 2 || m === 12 ? "winter" : m <= 5 ? "fruehling" : m <= 8 ? "sommer" : "herbst"
  }
  function darstellung() {
    const d = E.darstellung === "dunkel" || (E.darstellung === "auto" && matchMedia("(prefers-color-scheme: dark)").matches)
    const design = E.design === "jahreszeit" ? jahreszeit() : ALLE_DESIGNS.some(([k]) => k === E.design) ? E.design : "sonnig"
    document.documentElement.classList.toggle("dunkel", d)
    document.documentElement.dataset.design = design
    document.documentElement.style.setProperty("--schrift", E.schrift)
    document.querySelector('meta[name="theme-color"]').setAttribute("content", getComputedStyle(document.documentElement).getPropertyValue("--hg").trim() || (d ? "#0E1413" : "#F7F6F2"))
  }
  matchMedia("(prefers-color-scheme: dark)").addEventListener("change", () => { darstellung(); zeichnen() })

  const offeneEinkaeufe = () => S.einkauf.filter((x) => !x.erledigt).length
  function navKnopf(id, text, symbol, zahl) {
    return `<button class="nav ${U.bereich === id ? "an" : ""}" data-a="bereich" data-b="${id}" aria-current="${U.bereich === id ? "page" : "false"}">${sym(symbol)}<span>${text}</span>${zahl ? `<span class="zahl">${zahl}</span>` : ""}</button>`
  }

  function gerust() {
    const famName = (S.zugang && S.zugang.familie) || "Familie"
    const ok = !S.offline
    return `<div id="app" class="${U.bereich === "kalender" ? "mit-spalte" : ""}">
      <nav class="leiste" aria-label="Bereiche">
        <div class="marke"><div class="logo">${sym("Kalender")}</div><div><b>FamilienZeit</b><small>${e(famName)}</small></div></div>
        ${navKnopf("kalender", "Kalender", "Kalender")}
        ${navKnopf("einkauf", "Einkauf", "Einkauf", offeneEinkaeufe())}
        ${navKnopf("aufgaben", "Aufgaben", "Aufgaben", offeneAufgabenHeute().length)}
        ${navKnopf("essen", "Essen", "Essen")}
        <div class="nav-trenner"></div>
        ${navKnopf("kinder", "Kinder", "Kinder")}
        <span class="nur-breit">${navKnopf("wand", "Wandansicht", "Wand")}</span>
        <div class="unten">
          ${navKnopf("einstellungen", "Einstellungen", "Einstellungen")}
          <div class="stand ${ok ? "" : "weg"}" role="status"><span class="punkt"></span>${ok ? "Verbunden · " + e(S.zugang ? S.zugang.name : "") : S.pause ? "FamilienZeit macht Pause" : "Keine Verbindung"}</div>
        </div>
      </nav>
      <main id="haupt">${hauptInhalt()}</main>
      ${U.bereich === "kalender" ? `<aside class="spalte" aria-label="Als Nächstes">${spalte()}</aside>` : ""}
    </div>`
  }

  function hauptInhalt() {
    switch (U.bereich) {
      case "einkauf": return einkaufSeite()
      case "aufgaben": return aufgabenSeite()
      case "essen": return essenSeite()
      case "kinder": return `<div class="kopf"><div class="titel"><small>${e(datumLang(T.heute()))}</small><h1>Kinder</h1></div></div><div class="inhalt">${kinderInhalt(U.kinderPerson, true)}</div>`
      case "einstellungen": return einstellungenSeite()
      default: return kalenderSeite()
    }
  }

  // ---------- Kalender ----------
  function zeitraumKopf() {
    const t = U.ansicht === "monat" ? U.monatTag : U.tag
    if (U.ansicht === "tag") return [(t === T.heute() ? "Heute" : WT_LANG[T.wt(t)]) + " · KW " + kalenderwoche(t), T.tagNr(t) + ". " + MONATE[T.monat(t) - 1]]
    if (U.ansicht === "monat") return [String(T.jahr(t)), MONATE[T.monat(t) - 1]]
    if (U.ansicht === "agenda") return ["Ab heute", "Agenda"]
    const mo = T.montag(t, E.wochenstart)
    const kw = kalenderwoche(mo)
    const heuteWoche = T.montag(T.heute(), E.wochenstart) === mo
    return ["KW " + kw + (heuteWoche ? " · Diese Woche" : ""), MONATE[T.monat(mo) - 1] + (T.monat(T.plus(mo, 6)) !== T.monat(mo) ? " / " + MONATE[T.monat(T.plus(mo, 6)) - 1] : "")]
  }
  // Kalenderwoche der Woche, in der s liegt (wie in der App: bei Wochenstart Sonntag zählt der Montag danach)
  function kalenderwoche(s) {
    s = T.plus(T.montag(s, E.wochenstart), 1)
    const d = T.plus(s, 3 - T.wt(s))
    const erster = T.jahr(d) + "-01-04"
    return 1 + Math.round((T.utc(d) - T.utc(T.plus(erster, 3 - T.wt(erster)))) / (7 * 86400000))
  }
  function kalenderSeite() {
    const [klein, gross] = zeitraumKopf()
    return `<div class="kopf">
      <div class="titel"><small>${e(klein)}</small><h1>${e(gross)}</h1></div>
      <div class="schalter" role="tablist" aria-label="Ansicht">${ANSICHTEN.map(([id, text, s]) => `<button role="tab" aria-selected="${U.ansicht === id}" class="${U.ansicht === id ? "an" : ""}" data-a="ansicht" data-v="${id}">${sym(s)}<span>${text}</span></button>`).join("")}</div>
      ${U.ansicht !== "agenda" ? `<div class="blaettern"><button data-a="blaettern" data-v="-1" aria-label="Zurück">${sym("Links")}</button><button data-a="heute">Heute</button><button data-a="blaettern" data-v="1" aria-label="Weiter">${sym("Rechts")}</button></div>` : ""}
      ${FZ.darfSchreiben() ? `<button class="knopf" data-a="neu">${sym("Plus")} Neuer Termin</button>` : ""}
    </div>
    <div class="inhalt" id="kalender-inhalt">${ansichtInhalt()}</div>`
  }
  function ansichtInhalt() {
    switch (U.ansicht) {
      case "tag": return tagAnsicht()
      case "monat": return monatAnsicht()
      case "planer": return planerAnsicht()
      case "agenda": return agendaAnsicht()
      default: return wochenAnsicht()
    }
  }

  function wochenAnsicht() {
    const mo = T.montag(U.tag, E.wochenstart)
    let h = '<div class="woche eng">'
    for (let i = 0; i < 7; i++) {
      const tag = T.plus(mo, i)
      const liste = FZ.am(tag)
      const heute = tag === T.heute()
      h += `<section class="karte tagkarte ${heute ? "heute" : ""} ${T.wt(tag) >= 5 ? "wochenende" : ""}" aria-label="${e(datumLang(tag))}">
        <div class="tagkopf"><b>${T.tagNr(tag)}</b><span>${WT[T.wt(tag)]}</span>${heute ? '<span class="heute-tag">Heute</span>' : ""}${schilder(tag)}</div>
        ${liste.map((t) => pille(t, tag, { ort: true })).join("")}
        ${FZ.darfSchreiben() ? `<button class="neu" data-a="neu" data-tag="${tag}" aria-label="Neuer Termin am ${e(datumLang(tag))}">${sym("Plus")}</button>` : ""}
      </section>`
    }
    return h + "</div>"
  }

  function tagAnsicht() {
    const tag = U.tag
    const liste = FZ.am(tag)
    const ganz = liste.filter((t) => !t.von)
    const mitZeit = liste.filter((t) => t.von)
    const ab = Math.max(0, Math.min(7, ...mitZeit.map((t) => Math.floor(T.minuten(t.von) / 60))))
    const bis = Math.min(24, Math.max(21, ...mitZeit.map((t) => Math.ceil((t.bis && t.bis !== "00:00" ? T.minuten(t.bis) : 1440) / 60))))
    const H = 64
    // nebeneinander, wenn sich Termine überschneiden
    const spalten = []
    const lage = mitZeit.map((t) => {
      const s = T.minuten(t.von) + (t.beginn < tag ? -T.minuten(t.von) : 0)
      let en = t.bis ? (t.bis === "00:00" || t.ende > tag ? 1440 : T.minuten(t.bis)) : s + 60
      if (en <= s) en = s + 30
      let sp = spalten.findIndex((x) => x <= s)
      if (sp < 0) { sp = spalten.length; spalten.push(0) }
      spalten[sp] = en
      return { t, s, en, sp }
    })
    const n = Math.max(1, spalten.length)
    const jetzt = new Date()
    const jm = jetzt.getHours() * 60 + jetzt.getMinutes()
    let raster = ""
    for (let st = ab; st < bis; st++) raster += `<div class="stunde"><span>${String(st).padStart(2, "0")}:00</span></div>`
    const fertig = lage.map(({ t, s, en, sp }) => {
      const top = ((s - ab * 60) / 60) * H + 8
      const hoehe = Math.max(28, ((en - s) / 60) * H - 4)
      return pille(t, tag, { ort: true, stil: `top:${top}px;height:${hoehe}px;left:calc(70px + (100% - 84px) * ${sp / n});width:calc((100% - 84px) / ${n} - 6px)` })
    })
    return `<div class="tagansicht">
      ${schilder(tag) ? `<div>${schilder(tag)}</div>` : ""}
      ${ganz.length ? `<div class="karte ganztags">${ganz.map((t) => pille(t, tag)).join("")}</div>` : ""}
      <div class="karte zeitraster">${raster}${fertig.join("")}${tag === T.heute() && jm >= ab * 60 && jm < bis * 60 ? `<div class="jetzt" style="top:${((jm - ab * 60) / 60) * H + 8}px"></div>` : ""}</div>
      ${!liste.length ? `<div class="leer">${sym("Sonne")}<p>Nichts eingetragen. Ein freier Tag!</p></div>` : ""}
    </div>`
  }

  function monatAnsicht() {
    const t = U.monatTag
    const erster = t.slice(0, 8) + "01"
    const start = T.montag(erster, E.wochenstart)
    let h = '<div class="monat" role="grid">'
    h += '<div class="wt kw" aria-hidden="true">KW</div>'
    for (let i = 0; i < 7; i++) h += `<div class="wt">${WT[(i + E.wochenstart) % 7]}</div>`
    for (let i = 0; i < 42; i++) {
      const tag = T.plus(start, i)
      if (i === 35 && T.monat(tag) !== T.monat(erster)) break
      // Kalenderwoche vorn in jeder Zeile
      if (i % 7 === 0) h += `<div class="kw" aria-hidden="true">${kalenderwoche(tag)}</div>`
      const liste = FZ.am(tag)
      const b = FZ.besonderes(tag)
      const kl = ["mtag", T.monat(tag) !== T.monat(erster) ? "fremd" : "", tag === T.heute() ? "heute" : "", tag === U.tag ? "gewaehlt" : "", b && b.ferien ? "ferien" : "", b && b.feiertag ? "feiertag" : ""].join(" ")
      h += `<button class="${kl}" data-a="monatstag" data-tag="${tag}" aria-label="${e(datumLang(tag) + (liste.length ? ", " + liste.length + " Termine" : ""))}">
        <span class="nr">${T.tagNr(tag)}</span>
        ${liste.slice(0, 3).map((x) => `<span class="mbalken" style="--f:${terminFarbe(x)}">${x.von ? x.von + " " : ""}${e(x.titel)}</span>`).join("")}
        ${liste.length > 3 ? `<span class="mehr">+${liste.length - 3}</span>` : ""}
      </button>`
    }
    h += "</div>"
    const gew = U.tag
    const liste = FZ.am(gew)
    h += `<section class="karte monat-unten" aria-label="${e(datumLang(gew))}"><h2 class="abschnitt" style="margin:4px">${e(datumLang(gew))} ${schilder(gew)}</h2>
      ${liste.length ? liste.map((x) => pille(x, gew, { ort: true })).join("") : '<p class="leise-text" style="margin:4px;color:var(--leise);font-weight:600">Nichts eingetragen.</p>'}
      ${FZ.darfSchreiben() ? `<div><button class="knopf zart" data-a="neu" data-tag="${gew}">${sym("Plus")} Termin an diesem Tag</button></div>` : ""}</section>`
    return h
  }

  function planerAnsicht() {
    const mo = T.montag(U.tag, E.wochenstart)
    const leute = S.personen
    const spalten = [...leute.map((p) => ({ p })), { alle: true }]
    let h = `<table class="planer"><thead><tr><th style="width:92px"></th>${spalten.map((s) => s.p ? `<th>${bild(s.p, "1.2em")}<div>${e(s.p.name)}</div></th>` : `<th><span class="bild" style="--f:var(--prim);font-size:1.2em">${sym("Familie")}</span><div>Alle</div></th>`).join("")}</tr></thead><tbody>`
    for (let i = 0; i < 14; i++) {
      const tag = T.plus(mo, i)
      if (i === 7) h += `<tr class="wochentrenner"><td colspan="${spalten.length + 1}">KW ${kalenderwoche(tag)}</td></tr>`
      const liste = FZ.am(tag)
      h += `<tr class="${tag === T.heute() ? "heute" : ""}"><td class="tag"><b>${WT[T.wt(tag)]} ${T.tagNr(tag)}.</b><small>${MONATE[T.monat(tag) - 1].slice(0, 3)}</small>${schilder(tag)}</td>`
      for (const s of spalten) {
        const drin = liste.filter((t) => (s.p ? t.personen.includes(s.p.id) : !t.personen.length))
        h += `<td>${drin.map((t) => pille(t, tag, { ohneBilder: true })).join("")}</td>`
      }
      h += "</tr>"
    }
    return h + "</tbody></table>"
  }

  function agendaAnsicht() {
    const heute = T.heute()
    let h = '<div class="agenda">'
    let gefunden = 0
    let letzteWoche = null
    for (let i = 0; i < 120 && gefunden < 60; i++) {
      const tag = T.plus(heute, i)
      const liste = FZ.am(tag)
      if (!liste.length && !FZ.besonderes(tag)) continue
      if (!liste.length) continue
      gefunden++
      // Am ersten Tag jeder Woche steht die Kalenderwoche dabei
      const wo = T.montag(tag, E.wochenstart)
      const kwHier = wo !== letzteWoche ? " · KW " + kalenderwoche(wo) : ""
      letzteWoche = wo
      h += `<section class="karte agtag ${tag === heute ? "heute" : ""}"><div class="datum"><b>${T.tagNr(tag)}</b><span>${i === 0 ? "Heute" : i === 1 ? "Morgen" : WT[T.wt(tag)]} · ${MONATE[T.monat(tag) - 1].slice(0, 3)}${kwHier}</span></div>
        <div class="liste">${schilder(tag) ? `<div>${schilder(tag)}</div>` : ""}${liste.map((t) => pille(t, tag, { ort: true, symbol: true })).join("")}</div></section>`
    }
    if (!gefunden) h += `<div class="leer">${sym("Kalender")}<p>In den nächsten Monaten steht nichts an.</p></div>`
    return h + "</div>"
  }

  function countdowns(anzahl) {
    const heute = T.heute()
    const liste = []
    for (const t of S.termine) {
      if (!t.countdown) continue
      for (let i = 0; i < 400; i++) { const tag = T.plus(heute, i); const v = FZ.vorkommenAm(t, tag); if (v && v.beginn === tag) { liste.push({ t: v, tag, tage: i }); break } }
    }
    for (const p of S.personen) {
      if (!p.geburtstag) continue
      for (const j of [T.jahr(heute), T.jahr(heute) + 1]) {
        const g = FZ.am(j + p.geburtstag.slice(4)).find((x) => x.geburtstagVon === p.id)
        const tag = g ? g.beginn : null
        if (tag && tag >= heute && T.diff(heute, tag) <= 45) { liste.push({ t: g, tag, tage: T.diff(heute, tag) }); break }
      }
    }
    return liste.sort((a, b) => a.tage - b.tage).slice(0, anzahl || 5)
  }
  function countdownKarte(c) {
    const f = terminFarbe(c.t)
    return `<button class="karte countdown" data-a="termin" data-id="${e(c.t.geburtstagVon ? "" : (c.t.serie || c.t).id)}" data-tag="${c.tag}"><span class="ring" style="--f:${f}">${sym(bildFuer(c.t))}</span><span style="text-align:left"><b>${e(c.t.titel)}</b><span>${c.tage === 0 ? "Heute!" : c.tage === 1 ? "Morgen" : "Noch " + c.tage + " Tage"}</span></span></button>`
  }
  function spalte() {
    const heute = T.heute()
    let h = ""
    const cds = countdowns(4)
    if (cds.length) h += `<h3>Vorfreude</h3><div class="countdowns">${cds.map(countdownKarte).join("")}</div>`
    h += "<h3>Als Nächstes</h3>"
    let n = 0
    for (let i = 0; i < 30 && n < 12; i++) {
      const tag = T.plus(heute, i)
      const liste = FZ.am(tag).filter((t) => !vorbei(t, tag))
      if (!liste.length) continue
      h += `<div class="karte" style="padding:12px;display:flex;flex-direction:column;gap:6px"><b style="padding:0 4px">${i === 0 ? "Heute" : i === 1 ? "Morgen" : e(datumKurz(tag))}</b>${liste.map((t) => pille(t, tag)).join("")}</div>`
      n += liste.length
    }
    if (!n) h += `<div class="leer" style="padding:20px">${sym("Sonne")}<p>Gerade steht nichts an.</p></div>`
    return h
  }

  // ---------- Einkauf ----------
  function abteilungFuer(titel) {
    const s = " " + normal(titel) + " "
    let best = null
    for (const [w, a] of SY.einkauf) if (s.includes(w) && (!best || w.length > best[0].length)) best = [w, a]
    return best ? best[1] : "sonst"
  }
  function zerlegen(text) {
    return text.split(/,|\n|;| und /).map((x) => x.trim()).filter(Boolean).map((x) => {
      const m = x.match(/^(\d+[.,]?\d*\s*(?:x|l|ml|g|kg|stk\.?|stück|pck\.?|packungen?|dosen?|flaschen?|becher|bund|beutel|gläser|glas)?)\s+(.+)$/i)
      return m ? { menge: m[1].trim(), titel: m[2].trim() } : { menge: "", titel: x }
    })
  }
  function einkaufSeite() {
    const offen = S.einkauf.filter((x) => !x.erledigt)
    const erledigt = S.einkauf.filter((x) => x.erledigt).sort((a, b) => (b.geaendert > a.geaendert ? 1 : -1)).slice(0, 12)
    const schreiben = FZ.darfSchreiben()
    let h = `<div class="kopf"><div class="titel"><small>${offen.length === 1 ? "1 Sache" : offen.length + " Sachen"}</small><h1>Einkaufsliste</h1></div></div><div class="inhalt"><div class="schmal">`
    if (schreiben) h += `<form class="karte eingabe" data-form="einkauf">${sym("Plus")}<input name="text" autocomplete="off" placeholder="Was fehlt? z. B. 2 l Milch, Brot, Eier" aria-label="Was fehlt?"><button class="knopf" type="submit">Eintragen</button></form>`
    if (!offen.length) h += `<div class="leer">${sym("Einkauf")}<p>Alles da. Die Liste ist leer.</p></div>`
    for (const [key, name, zeichen] of ABTEILUNGEN) {
      const drin = offen.filter((x) => (ABTEILUNGEN.some((a) => a[0] === x.abteilung) ? x.abteilung : "sonst") === key)
      if (!drin.length) continue
      h += `<section class="karte gruppe"><h3>${sym(zeichen)} ${name}</h3>${drin.sort((a, b) => a.titel.localeCompare(b.titel)).map((x) => `<button class="zeile" data-a="einkauf" data-id="${x.id}" ${schreiben ? "" : "disabled"} aria-label="${e(x.titel)} abhaken"><span class="haken">${sym("Haken")}</span><span class="text">${e(x.titel)}${x.notiz ? `<small class="notiz">${e(x.notiz)}</small>` : ""}</span>${x.menge ? `<span class="menge">${e(x.menge)}</span>` : ""}</button>`).join("")}</section>`
    }
    if (erledigt.length) {
      h += `<h2 class="abschnitt">${sym("Einkauf")} Im Wagen${schreiben ? `<button class="knopf zart" style="margin-left:auto;padding:8px 14px" data-a="einkauf-aufraeumen">Aufräumen</button>` : ""}</h2><section class="karte gruppe">${erledigt.map((x) => `<button class="zeile erledigt" data-a="einkauf" data-id="${x.id}" ${schreiben ? "" : "disabled"} aria-label="${e(x.titel)} zurück auf die Liste"><span class="haken">${sym("Haken")}</span><span class="text">${e(x.titel)}${x.notiz ? `<small class="notiz">${e(x.notiz)}</small>` : ""}</span>${x.menge ? `<span class="menge">${e(x.menge)}</span>` : ""}</button>`).join("")}</section>`
    }
    return h + "</div></div>"
  }

  // ---------- Aufgaben ----------
  function dranAm(a, tag) {
    if (!a.takt) return a.tag === tag
    if (a.tag && tag < a.tag) return false
    if (a.takt === "daily") return true
    if (a.takt === "weekdays") return T.wt(tag) < 5
    if (a.takt === "weekly") return T.wt(tag) === (a.tag ? T.wt(a.tag) : 0)
    return false
  }
  // Abwechselnd: wie oft die Aufgabe vor [tag] schon dran war (wie Aufgaben.runde in der App)
  function runde(a, tag) {
    const start = a.tag || "2024-01-01"
    const tage = Math.round((T.utc(tag) - T.utc(start)) / 86400000)
    if (a.takt === "daily") return tage
    if (a.takt === "weekly") return Math.floor(tage / 7)
    if (a.takt === "weekdays") {
      if (tage <= 0) return Math.floor(tage / 7) * 5
      let n = Math.floor(tage / 7) * 5
      for (let t = T.plus(start, Math.floor(tage / 7) * 7); t < tag; t = T.plus(t, 1)) if (T.wt(t) < 5) n++
      return n
    }
    return 0
  }
  // Zeilen einer Aufgabe: jeder einzeln, Gemeinsam eine Zeile für alle, Abwechselnd nur wer dran ist
  function zeilenVon(a, tag, wer) {
    if (!wer.length) return [{ p: "", mit: [] }]
    if (wer.length === 1) return [{ p: wer[0], mit: [] }]
    if (a.art === "together") return [{ p: "", mit: wer }]
    if (a.art === "turns" && a.takt) return [{ p: wer[((runde(a, tag) % wer.length) + wer.length) % wer.length], mit: [] }]
    return wer.map((p) => ({ p, mit: [] }))
  }
  function pflichten(tag, nur) {
    const ids = new Set(S.personen.map((p) => p.id))
    const aus = []
    for (const a of S.aufgaben) {
      const ueber = !a.takt && a.tag && a.tag < tag
      const ohneDatum = !a.takt && !a.tag
      if (!dranAm(a, tag) && !ueber && !ohneDatum) continue
      for (const { p, mit } of zeilenVon(a, tag, a.personen.filter((p) => ids.has(p)))) {
        if (nur && !(p === nur || mit.includes(nur) || (!p && !mit.length))) continue
        const h = S.haken.find((x) => x.aufgabe === a.id && (!p || x.person === p) && (!a.takt || x.tag === tag))
        if ((ueber || ohneDatum) && h) continue
        aus.push({ a, person: p, mit, tag, haken: h || null, ueber })
      }
    }
    return aus.sort((x, y) => (!!x.haken - !!y.haken) || x.a.titel.localeCompare(y.a.titel))
  }
  const offeneAufgabenHeute = () => pflichten(T.heute()).filter((p) => !p.haken)
  function sterneWoche(pid) {
    const mo = T.montag(T.heute(), E.wochenstart)
    return S.haken.filter((h) => h.person === pid && h.tag >= mo && h.tag <= T.plus(mo, 6)).reduce((s, h) => s + h.sterne, 0)
  }
  function sterne(n) { return n ? `<span class="sterne">${Array.from({ length: n }, () => sym("Stern")).join("")}</span>` : "" }
  function namenListe(n) { return n.length < 2 ? n.join("") : n.slice(0, -1).join(", ") + " und " + n[n.length - 1] }
  function aufgabenZeile(x) {
    const p = x.person ? FZ.person(x.person) : null
    const mit = (x.mit || []).map(FZ.person).filter(Boolean)
    const fuer = p ? " für " + e(p.name) : mit.length ? " für " + e(namenListe(mit.map((m) => m.name))) + " zusammen" : ""
    return `<button class="zeile ${x.haken ? "erledigt" : ""}" data-a="aufgabe" data-id="${x.a.id}" data-p="${e(x.person)}" data-tag="${e(x.tag)}" aria-label="${e(x.a.titel)}${fuer}${x.haken ? ", erledigt" : ""}"><span class="haken">${sym("Haken")}</span>${p ? bild(p) : mit.length ? `<span class="bilder">${mit.slice(0, 3).map((m) => bild(m)).join("")}</span>` : ""}<span class="text">${e(x.a.titel)}${x.ueber ? ' <span class="schild">überfällig</span>' : ""}</span>${sterne(x.a.sterne)}</button>`
  }
  function aufgabenSeite() {
    const nur = U.aufgabenPerson
    const heute = pflichten(T.heute(), nur)
    const morgen = pflichten(T.plus(T.heute(), 1), nur).filter((x) => x.a.takt || x.a.tag === T.plus(T.heute(), 1))
    let h = `<div class="kopf"><div class="titel"><small>${heute.filter((x) => !x.haken).length} offen heute</small><h1>Aufgaben</h1></div></div><div class="inhalt"><div class="schmal">`
    const mitSternen = S.personen.filter((p) => S.aufgaben.some((a) => a.sterne && a.personen.includes(p.id)))
    if (mitSternen.length) h += `<div class="sternetafel">${mitSternen.map((p) => `<div class="karte">${bild(p)} ${e(p.name)} ${sym("Stern")} ${sterneWoche(p.id)}</div>`).join("")}</div>`
    h += `<div class="chips"><button class="chip ${!nur ? "an" : ""}" data-a="aufgaben-person" data-p="">Alle</button>${S.personen.map((p) => `<button class="chip ${nur === p.id ? "an" : ""}" data-a="aufgaben-person" data-p="${p.id}">${bild(p)} ${e(p.name)}</button>`).join("")}</div>`
    h += `<h2 class="abschnitt">Heute</h2>`
    h += heute.length ? `<section class="karte gruppe">${heute.map(aufgabenZeile).join("")}</section>` : `<div class="leer">${sym("Aufgaben")}<p>Heute ist nichts zu tun.</p></div>`
    if (morgen.length) h += `<h2 class="abschnitt">Morgen</h2><section class="karte gruppe" style="opacity:.8">${morgen.map((x) => aufgabenZeile({ ...x, haken: null })).join("").replace(/data-a="aufgabe"/g, "disabled")}</section>`
    return h + "</div></div>"
  }

  // ---------- Essen ----------
  function essenSeite() {
    const mo = T.montag(U.tag, E.wochenstart)
    let h = `<div class="kopf"><div class="titel"><small>KW ${kalenderwoche(mo)}</small><h1>Essensplan</h1></div>
      <div class="blaettern"><button data-a="blaettern" data-v="-1" aria-label="Vorige Woche">${sym("Links")}</button><button data-a="heute">Heute</button><button data-a="blaettern" data-v="1" aria-label="Nächste Woche">${sym("Rechts")}</button></div></div>
      <div class="inhalt"><div class="essen"><div></div>${SLOTS.map(([, n, s]) => `<div class="kopfzelle">${sym(s)} ${n}</div>`).join("")}`
    for (let i = 0; i < 7; i++) {
      const tag = T.plus(mo, i)
      h += `<div class="tagzelle ${tag === T.heute() ? "heute" : ""}">${WT_LANG[T.wt(tag)]}<small>${T.tagNr(tag)}. ${MONATE[T.monat(tag) - 1].slice(0, 3)}</small></div>`
      for (const [slot, name] of SLOTS) {
        const g = S.essen.filter((x) => x.tag === tag && x.slot === slot)
        if (g.length) h += `<div style="display:flex;flex-direction:column;gap:6px">${g.map((x) => `<button class="gericht" data-a="gericht" data-id="${x.id}">${e(x.titel)}${x.zutaten ? `<small>${e(x.zutaten)}</small>` : ""}</button>`).join("")}</div>`
        else h += FZ.darfSchreiben() ? `<button class="gericht leer" data-a="gericht" data-tag="${tag}" data-slot="${e(slot)}" aria-label="${name} am ${e(datumLang(tag))} eintragen">${sym("Plus")}</button>` : `<div class="gericht leer"></div>`
      }
    }
    return h + "</div></div>"
  }

  // ---------- Kinderansicht ----------
  function kinderInhalt(nur, mitWahl, wand) {
    const heute = T.heute()
    const std = new Date().getHours()
    const gruss = std < 11 ? "Guten Morgen" : std < 17 ? "Hallo" : std < 21 ? "Guten Abend" : "Gute Nacht"
    const mond = std >= 19 || std < 6
    const p = nur ? FZ.person(nur) : null
    const filter = (liste) => liste.filter((t) => !nur || t.personen.includes(nur) || !t.personen.length)
    const ding = (t, tag) => `<button class="kindding" style="--f:${terminFarbe(t)}" data-a="termin" data-id="${e(t.geburtstagVon ? "" : (t.serie || t).id)}" data-tag="${tag}">
      <span class="gross">${sym(bildFuer(t))}</span><span style="text-align:left;min-width:0"><b>${e(t.geburtstagVon ? (FZ.person(t.geburtstagVon) || {}).name + " hat Geburtstag" : ohneEmoji(t.titel))}</b>
      ${t.von ? `<span class="uhr">${sym("Uhr")} ${e(t.von)}</span>` : ""}</span><span class="bilder" style="margin-left:auto">${t.personen.map(FZ.person).filter(Boolean).slice(0, 3).map((x) => bild(x, "1.3em")).join("")}</span></button>`
    const tagKarte = (titel, tag) => {
      const liste = filter(FZ.am(tag))
      return `<section class="karte kindtag"><h3>${titel}</h3>${liste.length ? liste.map((t) => ding(t, tag)).join("") : `<div class="leer" style="padding:20px">${sym("Sonne")}<p>Nichts Besonderes. Zeit zum Spielen!</p></div>`}</section>`
    }
    let h = '<div class="kinder">'
    if (mitWahl && S.personen.length) h += `<div class="chips"><button class="chip ${!nur ? "an" : ""}" data-a="kinder-person" data-p="">Alle</button>${S.personen.map((x) => `<button class="chip ${nur === x.id ? "an" : ""}" data-a="kinder-person" data-p="${x.id}">${bild(x)} ${e(x.name)}</button>`).join("")}</div>`
    if (!wand) h += `<div class="gruss"><span class="sonne ${mond ? "mond" : ""}">${sym(mond ? "Mond" : "Sonne")}</span><div><h2>${gruss}${p ? ", " + e(p.name) : ""}!</h2><p>Heute ist ${WT_LANG[T.wt(heute)]}, der ${T.tagNr(heute)}. ${MONATE[T.monat(heute) - 1]}</p></div></div>`
    h += `<div class="kinder-tage">${tagKarte("Heute", heute)}${tagKarte("Morgen", T.plus(heute, 1))}</div>`
    const cds = countdowns(6).filter((c) => c.tage > 0 && (!nur || c.t.personen.includes(nur) || !c.t.personen.length))
    if (cds.length) {
      h += `<section class="karte schlafen"><h3>Wie oft noch schlafen?</h3>${cds.map((c) => `<div class="schlafzeile" style="--f:${terminFarbe(c.t)}"><span class="was"><span class="gross">${sym(bildFuer(c.t))}</span>${e(c.t.geburtstagVon ? (FZ.person(c.t.geburtstagVon) || {}).name + " hat Geburtstag" : ohneEmoji(c.t.titel))}</span>
        <span class="monde" aria-hidden="true">${Array.from({ length: Math.min(c.tage, 14) }, () => sym("Mond")).join("")}</span><span class="zahl">${c.tage === 1 ? "Noch 1 Mal" : "Noch " + c.tage + " Mal"}</span></div>`).join("")}</section>`
    }
    const pf = pflichten(heute, nur).filter((x) => x.person || x.mit.length || !nur)
    if (pf.length) h += `<section class="karte gruppe aemtchen"><h3 style="font-size:1.3em;color:var(--text)">${sym("Stern")} Ämtchen</h3>${pf.map(aufgabenZeile).join("")}</section>`
    return h + "</div>"
  }

  // ---------- Wandansicht ----------
  let wandUhr = null, wandMaus = null, wachbleiben = null
  function wandZeichnen() {
    let w = $(".wand")
    if (!w) {
      w = document.createElement("div")
      w.className = "wand"
      w.setAttribute("role", "region")
      w.setAttribute("aria-label", "Wandansicht")
      document.body.appendChild(w)
      w.addEventListener("mousemove", () => { w.classList.add("zeigen"); clearTimeout(wandMaus); wandMaus = setTimeout(() => w.classList.remove("zeigen"), 3000) })
      w.addEventListener("click", klick)
      if (navigator.wakeLock) navigator.wakeLock.request("screen").then((l) => { wachbleiben = l }).catch(() => {})
    }
    const jetzt = new Date()
    const heute = T.heute()
    const std = jetzt.getHours()
    w.classList.toggle("nacht", std >= 22 || std < 6)
    const steuer = `<div class="wand-steuer"><button class="${!E.wandKinder ? "an" : ""}" data-a="wand-modus" data-v="familie">${sym("Familie")} Familie</button><button class="${E.wandKinder ? "an" : ""}" data-a="wand-modus" data-v="kinder">${sym("Kinder")} Kinder</button><button data-a="vollbild">${sym(document.fullscreenElement ? "VollbildAus" : "Vollbild")} Vollbild</button><button data-a="wand-ende">${sym("Schliessen")} Beenden</button></div>`
    const kopf = `<div class="wand-kopf"><div class="wand-uhr">${T.uhr(jetzt)}</div><div class="wand-datum"><b>${WT_LANG[T.wt(heute)]}</b><span>${T.tagNr(heute)}. ${MONATE[T.monat(heute) - 1]} ${T.jahr(heute)} · KW ${kalenderwoche(heute)}</span> ${schilder(heute)}</div><div class="rechts">${steuer}</div></div>`
    if (E.wandKinder) {
      w.innerHTML = kopf + `<div class="wand-kinder">${kinderInhalt("", false, true)}</div><div></div>`
    } else {
      const liste = FZ.am(heute).filter((t) => !vorbei(t, heute) || !t.von)
      const tage = [1, 2, 3, 4].map((i) => T.plus(heute, i))
      const pf = pflichten(heute)
      const essen = S.essen.filter((x) => x.tag === heute).sort((a, b) => SLOTS.findIndex((s) => s[0] === a.slot) - SLOTS.findIndex((s) => s[0] === b.slot))
      const cds = countdowns(3)
      const einkauf = offeneEinkaeufe()
      const zettel = S.zettel.filter((z) => z.text && !(z.bis && z.bis < heute)).slice(0, 4)
      w.innerHTML = kopf + `<div class="wand-mitte">
        <section class="karte wand-heute"><h2>${sym("Sonne")} Heute</h2>${liste.length ? liste.map((t) => pille(t, heute, { ort: true, symbol: true })).join("") : `<p class="leise-text">Heute steht nichts mehr an.</p>`}</section>
        <div class="wand-tage eng">${tage.map((tag, i) => `<section class="karte wand-tag"><h2 style="font-size:1.05em">${i === 0 ? "Morgen" : WT_LANG[T.wt(tag)]}<span class="leise-text" style="font-size:.8em;margin-left:auto">${T.tagNr(tag)}.${T.monat(tag)}.</span></h2>${schilder(tag)}${FZ.am(tag).map((t) => pille(t, tag, { symbol: false })).join("") || '<p class="leise-text" style="margin:0">Frei</p>'}</section>`).join("")}</div>
      </div>
      <div class="wand-unten${zettel.length ? " mit-zettel" : ""}">
        ${zettel.length ? `<section class="karte"><h3>${sym("Pin")} Pinnwand</h3>${zettel.map((z) => { const p = S.personen.find((x) => x.nutzer && x.nutzer === z.von); return `<div class="wand-zettel">${p ? bild(p) : ""}<span>${e(z.text)}</span></div>` }).join("")}</section>` : ""}
        <section class="karte"><h3>${sym("Aufgaben")} Aufgaben heute</h3><div class="wand-aufgaben">${pf.length ? pf.map((x) => { const p = x.person ? FZ.person(x.person) : null; const mit = x.mit.map(FZ.person).filter(Boolean); return `<button class="${x.haken ? "erledigt" : ""}" data-a="aufgabe" data-id="${x.a.id}" data-p="${e(x.person)}" data-tag="${heute}">${p ? bild(p) : mit.length ? mit.slice(0, 3).map((m) => bild(m)).join("") : `<span class="bild" style="--f:var(--prim)">${sym("Familie")}</span>`}${e(x.a.titel)}${x.a.sterne ? " " + sym("Stern") : ""}</button>` }).join("") : '<span class="leise-text">Alles erledigt</span>'}</div></section>
        <section class="karte"><h3>${sym("Essen")} Essen heute</h3>${essen.length ? essen.map((x) => `<div style="font-weight:700">${e(SLOTS.find((s) => s[0] === x.slot)?.[1] || "")}: ${e(x.titel)}</div>`).join("") : '<span class="leise-text">Noch nichts geplant</span>'}${einkauf ? `<div class="leise-text" style="margin-top:.4em">${sym("Einkauf")} ${einkauf} auf der Einkaufsliste</div>` : ""}</section>
        <section class="karte"><h3>${sym("Sanduhr")} Vorfreude</h3>${cds.length ? cds.map((c) => `<div style="font-weight:700;display:flex;gap:.5em;align-items:center">${sym(bildFuer(c.t))} ${e(c.t.titel)} <span class="leise-text" style="margin-left:auto">${c.tage === 0 ? "heute" : c.tage === 1 ? "morgen" : c.tage + " Tage"}</span></div>`).join("") : '<span class="leise-text">Nichts geplant</span>'}</section>
      </div>`
    }
    fotosNachladen(w)
    if (!wandUhr) wandUhr = setInterval(() => { if ($(".wand")) wandZeichnen() }, 20000)
  }
  function wandBeenden() {
    const w = $(".wand")
    if (w) w.remove()
    clearInterval(wandUhr)
    wandUhr = null
    if (wachbleiben) { wachbleiben.release().catch(() => {}); wachbleiben = null }
    if (document.fullscreenElement) document.exitFullscreen().catch(() => {})
    if (location.hash) history.replaceState(null, "", location.pathname)
  }
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "visible" && $(".wand") && navigator.wakeLock && !wachbleiben) navigator.wakeLock.request("screen").then((l) => { wachbleiben = l }).catch(() => {})
  })

  // ---------- Einstellungen ----------
  function einstellungenSeite() {
    const z = S.zugang || {}
    const opt = (liste, wert) => liste.map(([v, t]) => `<option value="${v}" ${String(wert) === String(v) ? "selected" : ""}>${t}</option>`).join("")
    const erlaubt = "Notification" in window ? Notification.permission : "nein"
    return `<div class="kopf"><div class="titel"><small>Dieser Bildschirm</small><h1>Einstellungen</h1></div></div><div class="inhalt"><div class="schmal">
      <section class="karte" style="padding:20px;margin-bottom:16px"><div style="display:flex;gap:14px;align-items:center"><span class="bild" style="--f:var(--prim);font-size:1.5em">${sym("Wand")}</span><div><b style="font-size:1.15em">${e(z.name || "Bildschirm")}</b><div style="color:var(--leise);font-weight:600">${e(z.familie || "")} · ${z.rolle === "kind" ? "Nur ansehen" : "Ansehen und ändern"}</div></div></div>
        <div class="schutz">${sym("Schild")} Ende-zu-Ende-verschlüsselt: Der Schlüssel kam direkt vom Handy, der Server sieht nur Verschlüsseltes. Trennen kannst du jederzeit hier oder in der App unter Einstellungen → Familie.</div></section>
      <section class="karte" style="padding:8px 20px 16px;margin-bottom:16px"><h2 class="abschnitt" style="margin:14px 0 6px">Aussehen</h2>
        <label class="feld"><span>Design</span><select data-e="design">${opt(DESIGNS, E.design)}<optgroup label="Jahreszeiten">${opt(JAHRESZEITEN, E.design)}</optgroup><optgroup label="Feste">${opt(FESTE, E.design)}</optgroup></select></label>
        <label class="feld"><span>Darstellung</span><select data-e="darstellung">${opt([["auto", "Wie das Gerät"], ["hell", "Hell"], ["dunkel", "Dunkel"]], E.darstellung)}</select></label>
        <label class="feld"><span>Schriftgröße</span><select data-e="schrift">${opt([["0.9", "Klein"], ["1", "Normal"], ["1.15", "Groß"], ["1.3", "Sehr groß"]], E.schrift)}</select></label>
        <label class="feld"><span>Beim Öffnen zeigen</span><select data-e="start">${opt([["kalender", "Kalender"], ["wand", "Wandansicht"], ["kinder", "Kinderansicht"]], E.start)}</select></label>
        <label class="feld"><span>Woche beginnt am</span><select data-e="wochenstart">${opt([["0", "Montag"], ["6", "Sonntag"]], E.wochenstart)}</select></label></section>
      <section class="karte" style="padding:8px 20px 16px;margin-bottom:16px"><h2 class="abschnitt" style="margin:14px 0 6px">Erinnerungen</h2>
        <label class="umschalter"><span>Erinnerungen auf diesem Bildschirm<br><small style="color:var(--leise);font-weight:600">Solange die Seite offen ist, z. B. am Wandbildschirm${erlaubt === "denied" ? ". Der Browser hat Benachrichtigungen blockiert: in den Seiteneinstellungen erlauben." : ""}</small></span><input type="checkbox" data-e="erinnern" ${E.erinnern && erlaubt === "granted" ? "checked" : ""} ${erlaubt === "nein" ? "disabled" : ""}></label>
        <label class="umschalter"><span>Mit Ton</span><input type="checkbox" data-e="ton" ${E.ton ? "checked" : ""}></label>
        ${E.erinnern ? `<button class="knopf zart" data-a="probe">${sym("Glocke")} Probe-Erinnerung</button>` : ""}</section>
      <section class="karte" style="padding:16px 20px;display:flex;gap:10px;flex-wrap:wrap"><button class="knopf rot" data-a="trennen">${sym("Abmelden")} Bildschirm trennen</button><button class="knopf zart" data-a="neu-laden">${sym("Neu")} Neu laden</button></section>
      <p style="color:var(--blass);font-size:.85em;margin:18px 4px">FamilienZeit · Schrift Nunito (SIL OFL), Symbole Phosphor Icons (MIT), Schulferien OpenHolidays API (ODbL 1.0).</p>
    </div></div>`
  }

  // ---------- Dialoge ----------
  function dialog(html) {
    schliessen()
    const d = document.createElement("div")
    d.className = "schleier"
    d.innerHTML = `<div class="dialog" role="dialog" aria-modal="true">${html}</div>`
    d.addEventListener("click", (ev) => { if (ev.target === d) schliessen() })
    d.addEventListener("click", klick)
    d.addEventListener("submit", absenden)
    document.body.appendChild(d)
    fotosNachladen(d)
    const f = d.querySelector("input:not([type=checkbox]),textarea,button.knopf")
    if (f) setTimeout(() => f.focus(), 30)
    return d
  }
  function schliessen() { document.querySelectorAll(".schleier").forEach((x) => x.remove()) }
  function meldung(text) {
    document.querySelectorAll(".meldung").forEach((x) => x.remove())
    const m = document.createElement("div")
    m.className = "meldung"
    m.setAttribute("role", "status")
    m.textContent = text
    document.body.appendChild(m)
    setTimeout(() => m.remove(), 3200)
  }

  function terminDetails(id, tag) {
    const t = S.termine.find((x) => x.id === id)
    if (!t) return
    const v = FZ.vorkommenAm(t, tag) || t
    const leute = t.personen.map(FZ.person).filter(Boolean)
    const zeile = (s, inhalt) => `<div class="info-zeile">${sym(s)}<div>${inhalt}</div></div>`
    const wh = WIEDERHOLUNG.find((w) => w[0] === t.wiederholung)
    const bringt = t.bringt && FZ.person(t.bringt), holt = t.holt && FZ.person(t.holt)
    dialog(`<h2>${e(t.titel)}</h2><p class="unterzeile">${e(datumLang(v.beginn))}${v.ende > v.beginn ? " bis " + e(datumLang(v.ende)) : ""} · ${e(zeitText(v))}</p>
      ${leute.length ? zeile("Familie", leute.map((p) => `<span style="display:inline-flex;gap:6px;align-items:center;margin-right:12px;font-weight:700">${bild(p)} ${e(p.name)}</span>`).join("")) : ""}
      ${bringt || holt ? zeile("Auto", `${bringt ? "Bringt: <b>" + e(bringt.name) + "</b>" : ""}${bringt && holt ? " · " : ""}${holt ? "Holt ab: <b>" + e(holt.name) + "</b>" : ""}`) : ""}
      ${t.ort ? zeile("Ort", `<a href="https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(t.ort)}" target="_blank" rel="noopener noreferrer">${e(t.ort)}</a>`) : ""}
      ${t.notiz ? zeile("Notiz", e(t.notiz).replace(/\n/g, "<br>")) : ""}
      ${wh && t.wiederholung ? zeile("Wiederholen", e(wh[1]) + (t.wiederholenBis ? " bis " + e(datumKurz(t.wiederholenBis)) : "")) : ""}
      ${t.erinnerungen.length ? zeile("Glocke", t.erinnerungen.map((m) => e((ERINNERUNG.find((x) => x[0] === String(m)) || [0, m + " Min. vorher"])[1])).join(", ")) : ""}
      ${t.kopie ? zeile("Familie", "Aus einer anderen Gruppe geteilt. Ändern geht nur dort.") : ""}
      <div class="knoepfe">${FZ.darfSchreiben() && !t.kopie ? `<button class="knopf rot links" data-a="loeschen" data-id="${t.id}" data-tag="${v.beginn}">${sym("Loeschen")} Löschen</button><button class="knopf zart" data-a="bearbeiten" data-id="${t.id}">${sym("Stift")} Bearbeiten</button>` : ""}<button class="knopf" data-a="schliessen">Fertig</button></div>`)
  }

  function terminFormular(t, tag) {
    const neu = !t
    const heute = tag || U.tag || T.heute()
    t = t || { titel: "", beginn: heute, ende: heute, von: "09:00", bis: "10:00", personen: [], ort: "", notiz: "", wiederholung: "", wiederholenBis: null, ausgelassen: new Set(), erinnerungen: [15], countdown: false, bringt: "", holt: "" }
    const ganz = !t.von
    const opt = (liste, wert) => liste.map(([v, x]) => `<option value="${v}" ${String(wert) === String(v) ? "selected" : ""}>${x}</option>`).join("")
    const pOpt = (wert) => `<option value="">Niemand</option>` + S.personen.map((p) => `<option value="${p.id}" ${wert === p.id ? "selected" : ""}>${e(p.name)}</option>`).join("")
    dialog(`<form data-form="termin" data-id="${neu ? "" : t.id}"><h2>${neu ? "Neuer Termin" : "Termin bearbeiten"}</h2><p class="unterzeile">${t.wiederholung && !neu ? "Änderungen gelten für die ganze Serie." : "Für die ganze Familie sichtbar."}</p>
      <label class="feld"><span>Was?</span><input name="titel" required maxlength="120" value="${e(t.titel)}" placeholder="z. B. Turnen" autocomplete="off"></label>
      <div class="feld"><span>Für wen?</span><div class="chips" style="padding:2px 0">${S.personen.map((p) => `<label class="chip ${t.personen.includes(p.id) ? "an" : ""}" style="cursor:pointer"><input type="checkbox" class="versteckt" name="personen" value="${p.id}" ${t.personen.includes(p.id) ? "checked" : ""}>${bild(p)} ${e(p.name)}</label>`).join("")}</div></div>
      <label class="umschalter"><span>Ganztägig</span><input type="checkbox" name="ganz" ${ganz ? "checked" : ""}></label>
      <div class="reihe"><label class="feld"><span>Beginn</span><input type="date" name="beginn" required value="${t.beginn}"></label><label class="feld zeitfeld" ${ganz ? "hidden" : ""}><span>Uhrzeit</span><input type="time" name="von" value="${t.von || "09:00"}"></label></div>
      <div class="reihe"><label class="feld"><span>Ende</span><input type="date" name="ende" required value="${t.ende}"></label><label class="feld zeitfeld" ${ganz ? "hidden" : ""}><span>Uhrzeit</span><input type="time" name="bis" value="${t.bis || t.von || "10:00"}"></label></div>
      <div class="reihe"><label class="feld"><span>Wiederholen</span><select name="wiederholung">${opt(WIEDERHOLUNG, t.wiederholung)}</select></label><label class="feld"><span>Bis (optional)</span><input type="date" name="wbis" value="${t.wiederholenBis || ""}"></label></div>
      <div class="reihe"><label class="feld"><span>Bringt</span><select name="bringt">${pOpt(t.bringt)}</select></label><label class="feld"><span>Holt ab</span><select name="holt">${pOpt(t.holt)}</select></label></div>
      <label class="feld"><span>Ort</span><input name="ort" maxlength="200" value="${e(t.ort)}" autocomplete="off"></label>
      <label class="feld"><span>Notiz</span><textarea name="notiz" rows="2" maxlength="1000">${e(t.notiz)}</textarea></label>
      <label class="feld"><span>Erinnerung</span><select name="erinnerung">${opt(ERINNERUNG, t.erinnerungen.length ? t.erinnerungen[0] : "")}</select></label>
      <label class="umschalter"><span>Tage bis dahin zählen (Countdown)</span><input type="checkbox" name="countdown" ${t.countdown ? "checked" : ""}></label>
      <div class="knoepfe"><button type="button" class="knopf zart" data-a="schliessen">Abbrechen</button><button class="knopf" type="submit">${sym("Haken")} Speichern</button></div></form>`)
    const f = $(".schleier form")
    f.ganz.addEventListener("change", () => f.querySelectorAll(".zeitfeld").forEach((x) => (x.hidden = f.ganz.checked)))
    f.beginn.addEventListener("change", () => { if (f.ende.value < f.beginn.value) f.ende.value = f.beginn.value })
    f.querySelectorAll('input[name="personen"]').forEach((c) => c.addEventListener("change", () => c.parentElement.classList.toggle("an", c.checked)))
    t._roh = t
  }

  function gerichtFormular(x, tag, slot) {
    dialog(`<form data-form="gericht" data-id="${x ? x.id : ""}" data-tag="${x ? x.tag : tag}" data-slot="${x ? x.slot : slot}"><h2>${x ? "Gericht ändern" : "Was gibt es?"}</h2><p class="unterzeile">${e(datumLang(x ? x.tag : tag))} · ${e(SLOTS.find((s) => s[0] === (x ? x.slot : slot))[1])}</p>
      <label class="feld"><span>Gericht</span><input name="titel" required maxlength="120" value="${e(x ? x.titel : "")}" placeholder="z. B. Spaghetti Bolognese" autocomplete="off"></label>
      <label class="feld"><span>Zutaten (optional)</span><textarea name="zutaten" rows="2" maxlength="1000" placeholder="Nudeln, Hackfleisch, Tomaten">${e(x ? x.zutaten : "")}</textarea></label>
      <div class="knoepfe">${x ? `<button type="button" class="knopf rot links" data-a="gericht-loeschen" data-id="${x.id}">${sym("Loeschen")} Löschen</button>` : ""}${x && x.zutaten ? `<button type="button" class="knopf zart" data-a="zutaten-einkauf" data-id="${x.id}">${sym("Einkauf")} Auf die Einkaufsliste</button>` : ""}<button type="button" class="knopf zart" data-a="schliessen">Abbrechen</button><button class="knopf" type="submit">Speichern</button></div></form>`)
  }

  // ---------- Klicks ----------
  async function sicher(f, okText) {
    try {
      await f()
      if (okText) meldung(okText)
    } catch (err) {
      console.error(err)
      meldung(S.pause ? "FamilienZeit macht gerade Pause. Bitte später noch mal." : S.offline ? "Keine Verbindung. Bitte gleich noch mal." : err.status === 423 ? "Der Schlüssel fehlt noch. Bitte FamilienZeit auf einem Handy öffnen." : err.status === 403 ? "Dieser Bildschirm darf nur ansehen." : "Hat nicht geklappt. Bitte noch mal.")
    }
  }

  async function klick(ev) {
    const el = ev.target.closest("[data-a]")
    if (!el || el.disabled) return
    const a = el.dataset.a
    const d = el.dataset
    switch (a) {
      case "bereich":
        if (d.b === "wand") { U.bereich = "wand"; wandZeichnen(); return }
        U.bereich = d.b
        zeichnen()
        return
      case "ansicht": U.ansicht = d.v; E.ansicht = d.v; merkeE(); if (d.v === "monat") U.monatTag = U.tag; zeichnen(); return
      case "heute": U.tag = T.heute(); U.monatTag = U.tag; zeichnen(); return
      case "blaettern": {
        const n = +d.v
        if (U.bereich === "essen") U.tag = T.plus(U.tag, 7 * n)
        else if (U.ansicht === "tag") U.tag = T.plus(U.tag, n)
        else if (U.ansicht === "monat") { U.monatTag = T.plusMonate(U.monatTag.slice(0, 8) + "01", n); U.tag = U.monatTag }
        else if (U.ansicht === "planer") U.tag = T.plus(U.tag, 14 * n)
        else U.tag = T.plus(U.tag, 7 * n)
        zeichnen()
        return
      }
      case "monatstag": U.tag = d.tag; zeichnen(); return
      case "termin": {
        if (!d.id) return
        terminDetails(d.id, d.tag)
        return
      }
      case "neu": terminFormular(null, d.tag); return
      case "bearbeiten": { const t = S.termine.find((x) => x.id === d.id); if (t) terminFormular(t); return }
      case "loeschen": {
        const t = S.termine.find((x) => x.id === d.id)
        if (!t) return
        if (t.wiederholung) {
          dialog(`<h2>Wiederholten Termin löschen?</h2><p class="unterzeile">${e(t.titel)}</p><div class="knoepfe"><button class="knopf zart" data-a="schliessen">Abbrechen</button><button class="knopf zart" data-a="loeschen-einer" data-id="${t.id}" data-tag="${d.tag}">Nur am ${e(datumKurz(d.tag))}</button><button class="knopf rot" data-a="loeschen-alle" data-id="${t.id}">Alle</button></div>`)
        } else {
          dialog(`<h2>Termin löschen?</h2><p class="unterzeile">${e(t.titel)} kommt in den Papierkorb (30 Tage, zurückholen in der App).</p><div class="knoepfe"><button class="knopf zart" data-a="schliessen">Abbrechen</button><button class="knopf rot" data-a="loeschen-alle" data-id="${t.id}">Löschen</button></div>`)
        }
        return
      }
      case "loeschen-alle": schliessen(); sicher(() => FZ.speichern("events", d.id, { deleted_at: new Date().toISOString().replace("T", " ") }), "In den Papierkorb gelegt"); return
      case "loeschen-einer": {
        const t = S.termine.find((x) => x.id === d.id)
        schliessen()
        if (!t) return
        const aus = new Set(t.ausgelassen); aus.add(d.tag)
        sicher(() => FZ.speichern("events", t.id, FZ.terminFelder({ ...t, ausgelassen: aus })), "Dieser Tag ist gelöscht")
        return
      }
      case "schliessen": schliessen(); return
      case "einkauf": {
        const x = S.einkauf.find((y) => y.id === d.id)
        if (x) sicher(() => FZ.speichern("shopping", x.id, { done: !x.erledigt }))
        return
      }
      case "einkauf-aufraeumen": {
        const weg = S.einkauf.filter((x) => x.erledigt)
        sicher(async () => { for (const x of weg) await FZ.loeschen("shopping", x.id) }, "Aufgeräumt")
        return
      }
      case "aufgabe": {
        const auf = S.aufgaben.find((x) => x.id === d.id)
        if (!auf) return
        // Gemeinsam: jeder bekommt seinen Haken (und seine Sterne), zurücknehmen nimmt alle
        const ids = new Set(S.personen.map((p) => p.id))
        const mit = auf.art === "together" && !d.p ? auf.personen.filter((p) => ids.has(p)) : []
        if (mit.length > 1) {
          const alle = S.haken.filter((x) => x.aufgabe === auf.id && (!auf.takt || x.tag === d.tag) && mit.includes(x.person))
          if (alle.length) sicher(async () => { for (const x of alle) await FZ.loeschen("task_log", x.id) })
          else sicher(async () => { for (const p of mit) await FZ.speichern("task_log", null, { task: auf.id, person: p, day: d.tag }) }, auf.sterne ? "Super gemacht!" : "")
          return
        }
        const h = S.haken.find((x) => x.aufgabe === auf.id && (!d.p || x.person === d.p) && (!auf.takt || x.tag === d.tag))
        if (h) sicher(() => FZ.loeschen("task_log", h.id))
        else sicher(() => FZ.speichern("task_log", null, { task: auf.id, person: d.p || "", day: d.tag }), auf.sterne ? "Super gemacht!" : "")
        return
      }
      case "aufgaben-person": U.aufgabenPerson = d.p; zeichnen(); return
      case "kinder-person": U.kinderPerson = d.p; zeichnen(); return
      case "gericht": {
        const x = d.id ? S.essen.find((y) => y.id === d.id) : null
        if (!FZ.darfSchreiben()) return
        gerichtFormular(x, d.tag, d.slot)
        return
      }
      case "gericht-loeschen": schliessen(); sicher(() => FZ.loeschen("meals", d.id), "Gelöscht"); return
      case "zutaten-einkauf": {
        const x = S.essen.find((y) => y.id === d.id)
        schliessen()
        if (!x) return
        const teile = zerlegen(x.zutaten)
        sicher(async () => { for (const z of teile) await FZ.speichern("shopping", null, { title: z.titel, amount: z.menge, category: abteilungFuer(z.titel), done: false }) }, teile.length + " Sachen eingetragen")
        return
      }
      case "wand-modus": E.wandKinder = d.v === "kinder"; merkeE(); wandZeichnen(); return
      case "vollbild":
        if (document.fullscreenElement) document.exitFullscreen().catch(() => {})
        else document.documentElement.requestFullscreen().catch(() => {})
        setTimeout(wandZeichnen, 300)
        return
      case "wand-ende": wandBeenden(); U.bereich = "kalender"; zeichnen(); return
      case "trennen":
        dialog(`<h2>Bildschirm trennen?</h2><p class="unterzeile">Danach zeigt dieser Browser nichts mehr an. Zum erneuten Verbinden einfach wieder den QR-Code scannen.</p><div class="knoepfe"><button class="knopf zart" data-a="schliessen">Abbrechen</button><button class="knopf rot" data-a="trennen-ja">Trennen</button></div>`)
        return
      case "trennen-ja": FZ.trennen(); return
      case "neu-laden": location.reload(); return
      case "probe": erinnern("Probe-Erinnerung", "So sehen Erinnerungen auf diesem Bildschirm aus."); return
    }
  }

  async function absenden(ev) {
    const f = ev.target.closest("form[data-form]")
    if (!f) return
    ev.preventDefault()
    const art = f.dataset.form
    if (art === "einkauf") {
      const text = f.text.value.trim()
      if (!text) return
      const teile = zerlegen(text)
      f.text.value = ""
      sicher(async () => { for (const z of teile) await FZ.speichern("shopping", null, { title: z.titel.slice(0, 120), amount: z.menge.slice(0, 40), category: abteilungFuer(z.titel), done: false }) })
      return
    }
    if (art === "gericht") {
      const id = f.dataset.id || null
      const felder = { title: f.titel.value.trim().slice(0, 120), ingredients: f.zutaten.value.trim().slice(0, 1000) }
      if (!id) Object.assign(felder, { day: f.dataset.tag, slot: f.dataset.slot })
      schliessen()
      sicher(() => FZ.speichern("meals", id, felder), "Gespeichert")
      return
    }
    if (art === "termin") {
      const id = f.dataset.id || null
      const alt = id ? S.termine.find((x) => x.id === id) : null
      const ganz = f.ganz.checked
      const t = {
        titel: f.titel.value.trim(), beginn: f.beginn.value, ende: f.ende.value < f.beginn.value ? f.beginn.value : f.ende.value,
        von: ganz ? null : f.von.value || "09:00", bis: ganz ? null : f.bis.value || null,
        personen: Array.from(f.querySelectorAll('input[name="personen"]:checked')).map((x) => x.value),
        ort: f.ort.value.trim(), notiz: f.notiz.value.trim(), wiederholung: f.wiederholung.value, wiederholenBis: f.wbis.value || null,
        ausgelassen: alt ? alt.ausgelassen : new Set(), erinnerungen: f.erinnerung.value === "" ? [] : [+f.erinnerung.value], countdown: f.countdown.checked,
        bringt: f.bringt.value, holt: f.holt.value,
      }
      if (!t.titel) return
      schliessen()
      sicher(async () => { const nid = await FZ.speichern("events", id, FZ.terminFelder(t)); U.tag = t.beginn; U.monatTag = t.beginn; return nid }, id ? "Gespeichert" : "Eingetragen")
    }
  }

  function einstellungAendern(ev) {
    const el = ev.target.closest("[data-e]")
    if (!el) return
    const k = el.dataset.e
    let v = el.type === "checkbox" ? el.checked : el.value
    if (k === "schrift") v = +v
    if (k === "wochenstart") v = +v
    if (k === "erinnern" && v) {
      if (!("Notification" in window)) return
      Notification.requestPermission().then((p) => { E.erinnern = p === "granted"; merkeE(); zeichnen(); if (p === "granted") meldung("Erinnerungen sind an") })
      return
    }
    E[k] = v
    merkeE()
    darstellung()
    zeichnen()
  }

  // ---------- Erinnerungen (solange die Seite offen ist) ----------
  function piep() {
    try {
      const c = new (window.AudioContext || window.webkitAudioContext)()
      const o = c.createOscillator(), g = c.createGain()
      o.type = "sine"; o.frequency.value = 880
      g.gain.setValueAtTime(0.0001, c.currentTime); g.gain.exponentialRampToValueAtTime(0.2, c.currentTime + 0.02); g.gain.exponentialRampToValueAtTime(0.0001, c.currentTime + 0.6)
      o.connect(g); g.connect(c.destination); o.start(); o.stop(c.currentTime + 0.65)
      setTimeout(() => c.close(), 1000)
    } catch (_) {}
  }
  function erinnern(titel, text) {
    if (E.ton) piep()
    if ("Notification" in window && Notification.permission === "granted") {
      try { new Notification(titel, { body: text, icon: "symbol.svg", tag: titel + text }) } catch (_) {}
    }
    meldung(titel + (text ? " · " + text : ""))
  }
  function erinnerungenPruefen() {
    if (!E.erinnern || S.wartet || S.gesperrt) return
    const jetzt = Date.now()
    let gemerkt = {}
    try { gemerkt = JSON.parse(localStorage.getItem("fz_erinnert") || "{}") } catch (_) {}
    for (const tag of [T.heute(), T.plus(T.heute(), 1)]) {
      for (const t of FZ.am(tag)) {
        if (!t.erinnerungen || !t.erinnerungen.length || t.beginn !== tag) continue
        const basis = t.von ? T.datum(tag).getTime() + T.minuten(t.von) * 60000 : T.datum(tag).getTime() + 9 * 3600000
        for (const m of t.erinnerungen) {
          const wann = basis - m * 60000
          const key = (t.serie || t).id + tag + m
          if (jetzt >= wann && jetzt - wann < 15 * 60000 && !gemerkt[key]) {
            gemerkt[key] = jetzt
            erinnern(t.titel, (t.von ? t.von + " Uhr" : "Ganztägig") + (t.ort ? " · " + t.ort : "") + (m ? " · in " + (m >= 60 ? m / 60 + " Std." : m + " Min.") : ""))
          }
        }
      }
    }
    for (const k of Object.keys(gemerkt)) if (jetzt - gemerkt[k] > 3 * 86400000) delete gemerkt[k]
    localStorage.setItem("fz_erinnert", JSON.stringify(gemerkt))
  }

  // ---------- Zeichnen ----------
  function zeichnen() {
    const wurzel = $("#wurzel")
    if (!S.zugang || S.getrennt) return koppelnZeigen()
    if (S.gesperrt) return gesperrtZeigen()
    if (S.wartet) return wartenZeigen()
    const scroll = $(".inhalt") ? $(".inhalt").scrollTop : 0
    const fokusForm = document.activeElement && document.activeElement.closest && document.activeElement.closest("form[data-form='einkauf']")
    wurzel.innerHTML = gerust()
    if ($(".inhalt")) $(".inhalt").scrollTop = scroll
    if (fokusForm) { const i = $("form[data-form='einkauf'] input"); if (i) i.focus() }
    fotosNachladen(wurzel)
    if ($(".wand") || wandDanach) wandZeichnen()
    wandDanach = false
    document.title = (U.bereich === "kalender" ? "Kalender" : U.bereich.charAt(0).toUpperCase() + U.bereich.slice(1)) + " · FamilienZeit"
  }

  // ---------- Koppeln ----------
  let kopplung = null, koppelUhr = null
  async function koppelnZeigen() {
    const wurzel = $("#wurzel")
    if ($(".koppeln")) return
    wandBeenden()
    wurzel.innerHTML = `<div class="koppeln"><div class="karte koppel-karte">
      <div><p style="color:var(--prim);font-weight:800;margin:0 0 6px">FamilienZeit im Browser</p><h1>${S.getrennt ? "Dieser Bildschirm ist nicht mehr verbunden" : "Mit dem Handy verbinden"}</h1>
      <p style="color:var(--leise);font-weight:600;font-size:1.1em;margin:0">Für den PC, das Tablet oder den Bildschirm an der Wand. Ohne Anmeldung und ohne Passwort.</p>
      <ol><li><span>Öffne <b>FamilienZeit</b> auf deinem Handy, tippe auf <b>Familie</b> und dann auf <b>Bildschirm verbinden</b>.</span></li>
      <li><span>Scanne diesen Code mit dem Handy. Oder richte einfach die <b>Handy-Kamera</b> darauf.</span></li>
      <li><span>Wähle <b>Ansehen und ändern</b> oder <b>Nur ansehen</b> und tippe auf <b>Verbinden</b>.</span></li></ol>
      <div class="schutz">${sym("Schild")} Ende-zu-Ende-verschlüsselt: Den Familienschlüssel bekommt dieser Browser direkt von deinem Handy.</div></div>
      <div><div class="qr" id="qr" aria-label="QR-Code zum Verbinden"><div style="display:grid;place-items:center;height:100%"><span class="lade"></span></div></div><div class="codezeile" id="code">Code wird erzeugt …</div></div>
    </div></div>`
    try {
      kopplung = await FZ.koppelnStarten()
      const url = location.origin + "/k/" + kopplung.code + "#" + kopplung.fp
      const q = qrcode(0, "M")
      q.addData(url)
      q.make()
      $("#qr").innerHTML = q.createSvgTag({ cellSize: 6, margin: 0, scalable: true })
      $("#code").innerHTML = `Code zum Eintippen<b>${kopplung.code.slice(0, 4)}-${kopplung.code.slice(4)}</b><span style="font-size:.85em">Gilt 10 Minuten</span>`
      clearInterval(koppelUhr)
      const start = Date.now()
      koppelUhr = setInterval(async () => {
        if (Date.now() - start > 9.5 * 60000) { clearInterval(koppelUhr); $("#wurzel").innerHTML = ""; koppelnZeigen(); return }
        try {
          if (await FZ.koppelnAbholen(kopplung)) {
            clearInterval(koppelUhr)
            $("#code").innerHTML = `<span class="lade"></span> Verbunden! Daten werden geladen …`
            starten()
          }
        } catch (err) {
          if (err.status === 404) { clearInterval(koppelUhr); $("#wurzel").innerHTML = ""; koppelnZeigen() }
        }
      }, 2500)
    } catch (err) {
      $("#code").textContent = "Der Server ist gerade nicht erreichbar. Bitte die Seite neu laden."
    }
  }

  function wartenZeigen() {
    $("#wurzel").innerHTML = `<div class="koppeln"><div class="karte koppel-karte" style="grid-template-columns:1fr">
      <div><p style="color:var(--prim);font-weight:800;margin:0 0 6px">Fast geschafft</p><h1>Der Schlüssel kommt gleich vom Handy</h1>
      <p style="color:var(--leise);font-weight:600;font-size:1.1em">Eure Daten sind verschlüsselt. Sobald FamilienZeit auf einem Handy der Familie offen ist, bekommt dieser Bildschirm seinen Schlüssel und zeigt alles an.</p>
      <p style="display:flex;gap:10px;align-items:center;font-weight:700"><span class="lade"></span> Warte auf das Handy …</p></div></div></div>`
  }

  let wandDanach = false // war beim Sperren die Wandansicht offen? Dann danach wieder
  function gesperrtZeigen() {
    if (U.bereich === "wand") wandDanach = true
    wandBeenden()
    $("#wurzel").innerHTML = `<div class="koppeln"><div class="karte koppel-karte" style="grid-template-columns:1fr">
      <div><p style="color:var(--prim);font-weight:800;margin:0 0 6px">Gerade gesperrt</p><h1>Dieser Bildschirm zeigt im Moment nichts an</h1>
      <p style="color:var(--leise);font-weight:600;font-size:1.1em">Wer die Familie gegründet hat, kann ihn in der App unter Familie wieder entsperren. Danach geht es hier von selbst weiter.</p></div></div></div>`
  }

  // ---------- Start und regelmäßiges Abgleichen ----------
  let abgleichUhr = null
  function takt() {
    const min = S.wartet ? 0.25 : S.lage === "pause" ? 15 : S.lage === "sparsam" ? 5 : 2
    clearTimeout(abgleichUhr)
    abgleichUhr = setTimeout(async () => {
      if (document.visibilityState === "visible" || $(".wand") || S.gesperrt) { try { await FZ.abgleichen() } catch (_) {} }
      takt()
    }, min * 60000)
  }
  async function starten() {
    darstellung()
    if (!FZ.zugangLaden()) return koppelnZeigen()
    $("#wurzel").innerHTML = `<div class="koppeln"><span class="lade"></span></div>`
    try { await FZ.abgleichen() } catch (err) { if (S.getrennt) return zeichnen() }
    darstellung() // jetzt sind auch die Geburtstage bekannt
    zeichnen()
    if (U.bereich === "wand" && !S.wartet && !S.gesperrt) wandZeichnen()
    takt()
  }

  FZ.aufAenderung(() => {
    darstellung() // ein Geburtstag kann dazugekommen sein
    if (!S.zugang || S.getrennt) return zeichnen()
    if (document.querySelector(".schleier")) { const w = $(".wand"); if (w) wandZeichnen(); return }
    zeichnen()
  })
  document.addEventListener("visibilitychange", () => { if (document.visibilityState === "visible" && Date.now() - S.zuletzt > 30000) FZ.abgleichen().catch(() => {}) })
  window.addEventListener("online", () => FZ.abgleichen().catch(() => {}))
  document.addEventListener("click", (ev) => { if (!ev.target.closest(".schleier") && !ev.target.closest(".wand")) klick(ev) })
  document.addEventListener("submit", (ev) => { if (!ev.target.closest(".schleier")) absenden(ev) })
  document.addEventListener("change", einstellungAendern)
  document.addEventListener("keydown", (ev) => {
    if (ev.key === "Escape") { if ($(".schleier")) schliessen(); else if ($(".wand")) { wandBeenden(); U.bereich = "kalender"; zeichnen() } }
  })
  setInterval(erinnerungenPruefen, 30000)
  // Mitternacht: neu zeichnen, damit „Heute“ stimmt
  let letzterTag = T.heute()
  setInterval(() => { if (T.heute() !== letzterTag) { letzterTag = T.heute(); U.tag = letzterTag; darstellung(); zeichnen() } }, 60000)

  starten()
})()
