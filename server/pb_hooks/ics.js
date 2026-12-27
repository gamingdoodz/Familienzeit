// ICS-Feed (iCalendar, RFC 5545) für die Abo-Links. Wird mit require geladen, ist selbst kein Hook.
// Ohne Bibliothek und ohne Intl (gibt es im Server nicht): Sommerzeit für Europa wird selbst gerechnet.

// Zeitzonen mit Standardversatz in Minuten; eu = Sommerzeit wie in der EU (letzter Sonntag März/Oktober, 01:00 UTC)
const ZONEN = {
  UTC: { std: 0, eu: false },
  "Etc/UTC": { std: 0, eu: false },
  "Europe/London": { std: 0, eu: true }, "Europe/Dublin": { std: 0, eu: true }, "Europe/Lisbon": { std: 0, eu: true },
  "Europe/Helsinki": { std: 120, eu: true }, "Europe/Athens": { std: 120, eu: true }, "Europe/Bucharest": { std: 120, eu: true },
  "Europe/Sofia": { std: 120, eu: true }, "Europe/Riga": { std: 120, eu: true }, "Europe/Tallinn": { std: 120, eu: true },
  "Europe/Vilnius": { std: 120, eu: true }, "Europe/Kiev": { std: 120, eu: true }, "Europe/Kyiv": { std: 120, eu: true },
  "Europe/Istanbul": { std: 180, eu: false },
}
for (const z of ["Berlin", "Vienna", "Zurich", "Amsterdam", "Brussels", "Paris", "Rome", "Madrid", "Prague", "Warsaw",
  "Copenhagen", "Stockholm", "Oslo", "Luxembourg", "Budapest", "Bratislava", "Ljubljana", "Zagreb", "Belgrade",
  "Busingen", "Vaduz", "Monaco", "Malta", "Andorra", "San_Marino", "Vatican", "Gibraltar", "Tirane", "Sarajevo", "Skopje", "Podgorica"]) {
  ZONEN["Europe/" + z] = { std: 60, eu: true }
}

function letzterSonntag(jahr, monat) {
  const d = new Date(Date.UTC(jahr, monat + 1, 0, 1, 0, 0)) // letzter Tag des Monats, 01:00 UTC
  d.setUTCDate(d.getUTCDate() - d.getUTCDay())
  return d.getTime()
}

// Versatz der Zone zum UTC-Zeitpunkt ms, in Minuten
function versatz(zone, ms) {
  const z = ZONEN[zone]
  if (!z) return 0
  if (!z.eu) return z.std
  const jahr = new Date(ms).getUTCFullYear()
  return ms >= letzterSonntag(jahr, 2) && ms < letzterSonntag(jahr, 9) ? z.std + 60 : z.std
}

const zwei = (n) => (n < 10 ? "0" : "") + n
// Datum/Uhrzeit aus den UTC-Feldern eines Date: 20261215T150000
function zeitText(d) {
  return d.getUTCFullYear() + zwei(d.getUTCMonth() + 1) + zwei(d.getUTCDate()) + "T" + zwei(d.getUTCHours()) + zwei(d.getUTCMinutes()) + zwei(d.getUTCSeconds())
}
function tagText(d) {
  return d.getUTCFullYear() + zwei(d.getUTCMonth() + 1) + zwei(d.getUTCDate())
}
function lokal(ms, zone) {
  return new Date(ms + versatz(zone, ms) * 60000)
}
// PocketBase-Zeit "2026-12-15 14:00:00.000Z" → ms
function ms(text) {
  const t = Date.parse(String(text || "").replace(" ", "T"))
  return isNaN(t) ? null : t
}

function escape(t) {
  return String(t == null ? "" : t).replace(/\\/g, "\\\\").replace(/;/g, "\\;").replace(/,/g, "\\,").replace(/\r?\n/g, "\\n")
}

// Zeilen nach höchstens 75 Bytes falten (hier 60 Zeichen, Emojis bleiben ganz)
function falten(zeile) {
  const z = Array.from(zeile)
  if (z.length <= 60) return zeile
  const teile = []
  for (let i = 0; i < z.length; i += 60) teile.push((i ? " " : "") + z.slice(i, i + 60).join(""))
  return teile.join("\r\n")
}

function zeitzone(zone) {
  const z = ZONEN[zone]
  const o = (min) => (min < 0 ? "-" : "+") + zwei(Math.floor(Math.abs(min) / 60)) + zwei(Math.abs(min) % 60)
  const out = ["BEGIN:VTIMEZONE", "TZID:" + zone]
  if (z.eu) {
    const sommerAb = zwei(1 + z.std / 60) // 01:00 UTC in Ortszeit
    const winterAb = zwei(2 + z.std / 60)
    out.push("BEGIN:DAYLIGHT", "TZOFFSETFROM:" + o(z.std), "TZOFFSETTO:" + o(z.std + 60), "TZNAME:" + (z.std === 60 ? "MESZ" : "Sommerzeit"),
      `DTSTART:19700329T${sommerAb}0000`, "RRULE:FREQ=YEARLY;BYMONTH=3;BYDAY=-1SU", "END:DAYLIGHT")
    out.push("BEGIN:STANDARD", "TZOFFSETFROM:" + o(z.std + 60), "TZOFFSETTO:" + o(z.std), "TZNAME:" + (z.std === 60 ? "MEZ" : "Normalzeit"),
      `DTSTART:19701025T${winterAb}0000`, "RRULE:FREQ=YEARLY;BYMONTH=10;BYDAY=-1SU", "END:STANDARD")
  } else {
    out.push("BEGIN:STANDARD", "TZOFFSETFROM:" + o(z.std), "TZOFFSETTO:" + o(z.std), "DTSTART:19700101T000000", "END:STANDARD")
  }
  out.push("END:VTIMEZONE")
  return out
}

const REGELN = { daily: "DAILY", weekly: "WEEKLY", biweekly: "WEEKLY;INTERVAL=2", monthly: "MONTHLY", yearly: "YEARLY" }

module.exports = {
  versatz,
  ZONEN,

  // Gehört der Termin zur Person? (leer = für alle; auch Bringen und Abholen zählt)
  gehoertZu(ev, person) {
    if (!person) return true
    const p = ev.persons || []
    return p.length === 0 || p.indexOf(person) >= 0 || ev.brings === person || ev.picks_up === person
  },

  // Lesbare Kopie auf das kürzen, was der Link zeigt (auch von älteren Apps, die mehr schicken). Link für eine Person:
  // Geburtstag nur von ihr, Namen nur von ihr und von Personen, die in ihren Terminen vorkommen.
  // Gleiche Regel in AboKopie.kt (App) und Migration 1700000018.
  kopieKuerzen(kopie, person) {
    const termine = kopie.termine.filter((t) => t && this.gehoertZu(t, person))
    if (!person) return { personen: kopie.personen, termine }
    const noetig = {}
    noetig[person] = true
    for (const t of termine) for (const id of (t.persons || []).concat([t.brings, t.picks_up])) if (id) noetig[id] = true
    const personen = {}
    for (const id of Object.keys(kopie.personen)) {
      if (!noetig[id]) continue
      const p = kopie.personen[id] || {}
      personen[id] = id === person ? p : { id, name: p.name }
    }
    return { personen, termine }
  },

  // ev: { id, title, start_at, end_at, all_day, time_zone, persons[], brings, picks_up, location, note, repeat,
  //       repeat_until, skip_dates[], updated }, personen: { id: {name, birthday} }
  // link: Kennung des Abo-Links, gehört in jede UID. Der Sailfish-Kalender erlaubt jede UID nur einmal auf dem Handy:
  // Familien- und Personen-Link nebeneinander oder ein vorher geöffneter Export ließen sich sonst nicht speichern.
  kalender({ name, termine, personen, geburtstage, ttl, jetzt, wartet, link, endet, abgelaufen }) {
    const uid = (id) => "UID:" + id + (link ? "-" + link : "") + "@familienzeit"
    const z = ["BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//gamingdoodz//FamilienZeit//DE", "CALSCALE:GREGORIAN", "METHOD:PUBLISH",
      "X-WR-CALNAME:" + escape(name), "X-WR-TIMEZONE:Europe/Berlin",
      "REFRESH-INTERVAL;VALUE=DURATION:" + ttl, "X-PUBLISHED-TTL:" + ttl]
    const zonen = {}
    for (const ev of termine) if (!ev.all_day && ZONEN[ev.time_zone]) zonen[ev.time_zone] = true
    for (const zone of Object.keys(zonen)) z.push(...zeitzone(zone))
    const stempel = zeitText(new Date(jetzt)) + "Z"
    for (const ev of termine) {
      const s = ms(ev.start_at)
      if (s == null) continue
      const e = Math.max(ms(ev.end_at) || s, s)
      const namen = (ev.persons || []).map((id) => personen[id] && personen[id].name).filter(Boolean)
      z.push("BEGIN:VEVENT", uid(ev.id), "DTSTAMP:" + stempel)
      if (ms(ev.updated)) z.push("LAST-MODIFIED:" + zeitText(new Date(ms(ev.updated))) + "Z")
      z.push("SUMMARY:" + escape(ev.title))
      const zone = ZONEN[ev.time_zone] ? ev.time_zone : null
      if (ev.all_day) {
        // Ganztägig: start_at/end_at = erster/letzter Tag 00:00 UTC (einschließlich)
        z.push("DTSTART;VALUE=DATE:" + tagText(new Date(s)), "DTEND;VALUE=DATE:" + tagText(new Date(e + 86400000)), "TRANSP:TRANSPARENT")
      } else if (zone) {
        z.push(`DTSTART;TZID=${zone}:` + zeitText(lokal(s, zone)))
        if (e > s) z.push(`DTEND;TZID=${zone}:` + zeitText(lokal(e, zone)))
      } else {
        z.push("DTSTART:" + zeitText(new Date(s)) + "Z")
        if (e > s) z.push("DTEND:" + zeitText(new Date(e)) + "Z")
      }
      const regel = REGELN[ev.repeat]
      if (regel) {
        let r = "RRULE:FREQ=" + regel
        const bis = ms(ev.repeat_until)
        if (bis != null) {
          if (ev.all_day) r += ";UNTIL=" + tagText(new Date(bis))
          else {
            const ende = bis + 86399000 // 23:59:59 des Tages (Ortszeit)
            r += ";UNTIL=" + zeitText(new Date(ende - (zone ? versatz(zone, ende) : 0) * 60000)) + "Z"
          }
        }
        z.push(r)
        const tage = (ev.skip_dates || []).filter((t) => /^\d{4}-\d{2}-\d{2}/.test(t)).sort()
        if (tage.length) {
          if (ev.all_day) {
            z.push("EXDATE;VALUE=DATE:" + tage.map((t) => t.slice(0, 10).replace(/-/g, "")).join(","))
          } else {
            const uhr = zeitText(zone ? lokal(s, zone) : new Date(s)).slice(8)
            const liste = tage.map((t) => t.slice(0, 10).replace(/-/g, "") + uhr)
            z.push(zone ? `EXDATE;TZID=${zone}:` + liste.join(",") : "EXDATE:" + liste.map((x) => x + "Z").join(","))
          }
        }
      }
      if (ev.location) z.push("LOCATION:" + escape(ev.location))
      const bringt = personen[ev.brings] && personen[ev.brings].name
      const holt = personen[ev.picks_up] && personen[ev.picks_up].name
      const beschreibung = [ev.note, namen.length ? "Für: " + namen.join(", ") : "", bringt ? "Bringt: " + bringt : "", holt ? "Holt ab: " + holt : ""]
        .filter(Boolean).join("\n")
      if (beschreibung) z.push("DESCRIPTION:" + escape(beschreibung))
      if (namen.length) z.push("CATEGORIES:" + namen.map(escape).join(","))
      z.push("END:VEVENT")
    }
    for (const p of geburtstage) {
      const g = ms(p.birthday)
      if (g == null) continue
      const d = new Date(g)
      const schalt = d.getUTCMonth() === 1 && d.getUTCDate() === 29
      z.push("BEGIN:VEVENT", uid("geburtstag-" + p.id), "DTSTAMP:" + stempel,
        "SUMMARY:" + escape("Geburtstag " + p.name + " 🎂"),
        "DTSTART;VALUE=DATE:" + tagText(d), "DTEND;VALUE=DATE:" + tagText(new Date(g + 86400000)),
        schalt ? "RRULE:FREQ=YEARLY;BYMONTH=2;BYMONTHDAY=-1" : "RRULE:FREQ=YEARLY", "TRANSP:TRANSPARENT", "END:VEVENT")
    }
    // Ganztägiger Hinweis im Kalender (Zeitpunkt in ms)
    const hinweis = (id, titel, wann) => {
      const tag = lokal(wann, "Europe/Berlin")
      z.push("BEGIN:VEVENT", uid(id), "DTSTAMP:" + stempel, "SUMMARY:" + escape(titel),
        "DTSTART;VALUE=DATE:" + tagText(tag), "DTEND;VALUE=DATE:" + tagText(new Date(tag.getTime() + 86400000)),
        "TRANSP:TRANSPARENT", "END:VEVENT")
    }
    // Verschlüsselte Familie, das Handy hat noch keine Kopie abgelegt: ein Hinweis statt eines leeren Kalenders
    if (wartet) hinweis("wartet", "FamilienZeit einmal öffnen, dann kommen die Termine", jetzt)
    if (endet) hinweis("endet", "Abo-Link läuft ab (in FamilienZeit unter „Andere Kalender“ verlängern)", endet)
    if (abgelaufen) hinweis("abgelaufen", "Abo-Link abgelaufen (in FamilienZeit unter „Andere Kalender“ verlängern)", jetzt)
    z.push("END:VCALENDAR")
    return z.map(falten).join("\r\n") + "\r\n"
  },
  // Feed aus der Datenbank (Familie ohne Verschlüsselung). null = Person gibt es nicht.
  feedAusDatenbank(e, lib, fam, person, familie, ttl, link, endet) {
    const pRecs = e.app.findRecordsByFilter("persons", "family = {:f}", "", 0, 0, { f: fam })
    const personen = {}
    for (const p of pRecs) personen[p.id] = { id: p.id, name: p.getString("name"), birthday: p.getString("birthday") }
    if (person && !personen[person]) return null

    // Vergangenes älter als ein Jahr bleibt draußen (hält den Feed klein), Serien bleiben ganz
    const grenze = lib.zeit(-365 * 24 * 3600 * 1000)
    const recs = e.app.findRecordsByFilter(
      "events",
      "family = {:f} && deleted_at = '' && sicht = '' && (end_at >= {:g} || (repeat != '' && (repeat_until = '' || repeat_until >= {:g})))",
      "start_at", 5000, 0, { f: fam, g: grenze },
    )
    const termine = []
    for (const r of recs) {
      let skip = []
      try { skip = JSON.parse(r.getString("skip_dates") || "[]") || [] } catch (_) {}
      const ev = {
        id: r.id, title: r.getString("title"), start_at: r.getString("start_at"), end_at: r.getString("end_at"),
        all_day: r.getBool("all_day"), time_zone: r.getString("time_zone"), persons: r.getStringSlice("persons"),
        brings: r.getString("brings"), picks_up: r.getString("picks_up"), location: r.getString("location"),
        note: r.getString("note"), repeat: r.getString("repeat"), repeat_until: r.getString("repeat_until"),
        skip_dates: Array.isArray(skip) ? skip.map(String) : [], updated: r.getString("updated"),
      }
      if (this.gehoertZu(ev, person)) termine.push(ev)
    }
    const geburtstage = Object.keys(personen).map((id) => personen[id]).filter((p) => p.birthday && (!person || p.id === person))
    const name = "FamilienZeit – " + (person ? personen[person].name : familie.getString("name"))
    return this.kalender({ name, termine, personen, geburtstage, ttl, jetzt: Date.now(), link, endet })
  },

  abliefern(e, lib, abo, text) {
    // Zuletzt abgerufen (höchstens stündlich gespeichert), damit die App zeigen kann, dass das Abo läuft
    const zuletzt = Date.parse(String(abo.getString("abgerufen") || "").replace(" ", "T"))
    if (isNaN(zuletzt) || Date.now() - zuletzt > 3600 * 1000) {
      try { abo.set("abgerufen", lib.zeit()); e.app.saveNoValidate(abo) } catch (_) {}
    }

    // Bewusst ohne ETag und 304: Caddy hängt beim Packen „-gzip“ an den ETag, in der 304-Antwort fehlt das. Der
    // Webkalender von Sailfish (Jolla) hält die leere 304-Antwort dann für neuen Inhalt und löscht alle Termine.
    // If-None-Match wird nicht beachtet, so füllen sich schon geleerte Kalender beim nächsten Abgleich wieder.
    e.response.header().set("Cache-Control", "private, max-age=900")
    e.response.header().set("X-Robots-Tag", "noindex")
    e.response.header().set("Content-Disposition", 'inline; filename="familienzeit.ics"')
    e.response.header().set("Content-Type", "text/calendar; charset=utf-8") // bleibt, string() setzt nur, wenn leer
    return e.string(200, text)
  },
}
