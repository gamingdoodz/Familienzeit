// Hilfen für umfrage.pb.js (wird mit require geladen, ist selbst kein Hook).
const lib = require(`${__hooks}/lib.js`)
const schutz = require(`${__hooks}/schutz.js`)

const TAG = 24 * 3600 * 1000
const HOECHSTENS = { FAMILIE: 60, TERMIN: 6, ANTWORTEN: 100 }
const ANONYM_AB = 3 // vorher gibt der Server bei anonymen Abstimmungen keine Stimmen heraus (gleich in daten/Umfrage.kt und web/umfrage.js)

const geheimtext = (roh, max) => {
  const t = String(roh || "")
  if (t.length > max || !/^fz1:[A-Za-z0-9+/]{38,}$/.test(t)) throw new BadRequestError("Angaben ungültig.")
  return t
}

function bisSetzen(rec, roh) {
  const t = Date.parse(String(roh || "").replace(" ", "T"))
  if (isNaN(t) || t <= Date.now() || t > Date.now() + 3700 * TAG) throw new BadRequestError("Ablaufdatum ungültig.")
  rec.set("bis", new Date(t).toISOString().replace("T", " "))
}

// Verschlossen mit dem Familienschlüssel; nur in einer (noch) nicht verschlüsselten Familie lesbar
function linkSetzen(app, rec, roh) {
  const link = String(roh || "")
  const verschluesselt = !!app.findRecordById("families", rec.getString("family")).getString("schluessel")
  if (!link || link.length > 1000 || (verschluesselt && link.indexOf("fz1:") !== 0)) throw new BadRequestError("Link ungültig.")
  rec.set("link", link)
}

function platzPruefen(app) {
  if (schutz.platz(app) === "voll") throw new ApiError(507, "Der Server ist gerade voll. Bitte später noch mal.")
}

// Termin gibt es, er liegt nicht im Papierkorb, und dieses Konto darf ihn sehen („Wer sieht das?“)
function sichtbarerTermin(app, auth, id, konten) {
  let t = null
  try { t = app.findRecordById("events", id) } catch (_) {}
  if (!t || t.getString("family") !== auth.getString("family") || t.getString("deleted_at")) return null
  const kontoVon = (pid) => {
    if (!konten.da) {
      konten.da = {}
      for (const p of app.findRecordsByFilter("persons", "family = {:f}", "", 0, 0, { f: auth.getString("family") })) konten.da[p.id] = p.getString("user")
    }
    return konten.da[pid] || ""
  }
  return lib.sichtbarFuer(t, auth, kontoVon) ? t : null
}

// Ohne Termin sieht die ganze Familie die Abstimmung, sonst wer den Termin sieht
const sichtbar = (app, auth, event, konten) => !event || !!sichtbarerTermin(app, auth, event, konten)

const antwortenVon = (app, id) => app.findRecordsByFilter("umfrage_antworten", "umfrage = {:u}", "created", HOECHSTENS.ANTWORTEN, 0, { u: id })

const zahl = (app, id) => app.countRecords("umfrage_antworten", $dbx.hashExp({ umfrage: id }))

// Anonyme Stimmen: nur der Inhalt, ohne Zeit und nach dem Geheimtext sortiert (also zufällig), erst ab ANONYM_AB
const anonymeStimmen = (app, id) => {
  const alle = antwortenVon(app, id).map((a) => a.getString("inhalt")).sort()
  return alle.length >= ANONYM_AB ? alle : []
}

const scheinWert = (roh) => {
  const schein = String(roh || "")
  if (!/^[A-Za-z0-9]{24,64}$/.test(schein)) throw new BadRequestError("Angaben ungültig.")
  return $security.sha256("FamilienZeit-Umfrage-Schein:" + schein)
}

// Mitglied stimmt anonym ab: Die Stimme bekommt nur den Schein des Handys, das Konto steht getrennt davon in "gestimmt"
function anonymAntworten(app, umfrage, konto, schein, inhalt) {
  app.runInTransaction((tx) => {
    const u = tx.findRecordById("umfragen", umfrage.id)
    const wer = u.getString("gestimmt").split(",").filter(Boolean)
    const schon = wer.indexOf(konto) >= 0
    let da = false
    try { tx.findFirstRecordByFilter("umfrage_antworten", "umfrage = {:u} && user = '' && schein = {:s}", { u: u.id, s: schein }); da = true } catch (_) {}
    if (schon !== da) {
      if (!schon && !inhalt) return
      throw new BadRequestError("Du hast schon auf einem anderen Gerät abgestimmt.")
    }
    antworten(tx, u, { schein }, inhalt)
    const neu = tx.findRecordById("umfragen", u.id)
    neu.set("gestimmt", (inhalt ? (schon ? wer : wer.concat([konto])) : wer.filter((k) => k !== konto)).sort().join(","))
    tx.save(neu)
  })
}

// Antwort anlegen, ändern oder (inhalt leer) zurückziehen. wer: { user } oder { schein }
function antworten(app, umfrage, wer, inhalt) {
  app.runInTransaction((tx) => {
    let rec = null
    try {
      rec = tx.findFirstRecordByFilter("umfrage_antworten", "umfrage = {:u} && user = {:n} && schein = {:s}", { u: umfrage.id, n: wer.user || "", s: wer.schein || "" })
    } catch (_) {}
    const anonym = umfrage.getBool("anonym")
    // Anonyme Stimme ändern: neu anlegen, sonst stünde da, wann sie geändert wurde
    if (rec && (!inhalt || anonym)) {
      if (inhalt) geheimtext(inhalt, 1500)
      tx.delete(rec)
      rec = null
    }
    if (inhalt) {
      if (!rec) {
        platzPruefen(app)
        if (tx.countRecords("umfrage_antworten", $dbx.hashExp({ umfrage: umfrage.id })) >= HOECHSTENS.ANTWORTEN) throw new BadRequestError("Es sind schon sehr viele Antworten da. Bitte direkt Bescheid geben.")
        rec = new Record(tx.findCollectionByNameOrId("umfrage_antworten"))
        rec.set("family", umfrage.getString("family"))
        rec.set("umfrage", umfrage.id)
        rec.set("user", wer.user || "")
        rec.set("schein", wer.schein || "")
        // Anonym: auch der Zeitpunkt der Stimme bleibt nicht stehen
        if (anonym) for (const f of ["created", "updated"]) rec.setRaw(f, umfrage.getDateTime("created"))
      }
      rec.set("inhalt", geheimtext(inhalt, 1500))
      tx.save(rec)
    }
    tx.save(tx.findRecordById("umfragen", umfrage.id)) // neuer Stand: die Handys holen die Antworten
  })
}

module.exports = {
  // Hat sich für die Familie etwas geändert? Steht im Abgleich, damit die Handys nur dann fragen.
  stand(app, fam) {
    const n = app.countRecords("umfragen", $dbx.hashExp({ family: fam }))
    if (!n) return ""
    const neu = app.findRecordsByFilter("umfragen", "family = {:f}", "-updated", 1, 0, { f: fam })[0]
    return n + "_" + neu.getString("updated")
  },

  liste(e) {
    const fam = e.auth.getString("family")
    const konten = {}
    const alle = !fam || e.auth.getBool("bildschirm") ? [] : e.app.findRecordsByFilter("umfragen", "family = {:f}", "created", HOECHSTENS.FAMILIE, 0, { f: fam })
    const neueApp = String(e.request.url.query().get("v") || "") === "2" // ältere kennen anonyme Abstimmungen nicht
    return e.json(200, {
      stand: fam ? this.stand(e.app, fam) : "",
      umfragen: alle.filter((u) => (neueApp || !u.getBool("anonym")) && sichtbar(e.app, e.auth, u.getString("event"), konten)).map((u) => ({
        id: u.id, event: u.getString("event"), user: u.getString("user"), link: u.getString("link"), inhalt: u.getString("inhalt"),
        aussen: u.getBool("aussen"), zeigen: u.getBool("zeigen"), beendet: u.getBool("beendet"), bis: u.getString("bis"),
        ...(u.getBool("anonym") ? { anonym: true, stimmen: zahl(e.app, u.id), gestimmt: u.getString("gestimmt").split(",").indexOf(e.auth.id) >= 0 } : {}),
        antworten: u.getBool("anonym") ? anonymeStimmen(e.app, u.id).map((inhalt) => ({ inhalt })) : antwortenVon(e.app, u.id).map((a) => ({ id: a.id, user: a.getString("user"), inhalt: a.getString("inhalt"), updated: a.getString("updated") })),
      })),
    })
  },

  ausfuehren(e) {
    const body = e.requestInfo().body || {}
    const fam = e.auth.getString("family")
    if (!fam) throw new BadRequestError("Erst eine Familie gründen oder beitreten.")
    if (e.auth.getBool("bildschirm")) throw new ForbiddenError("Bildschirme können nur ansehen.")
    const aktion = String(body.aktion || "")
    const rolle = e.auth.getString("role")
    const gross = rolle === "ersteller" || rolle === "erwachsener"
    if (aktion !== "antworten" && !gross) throw new ForbiddenError("Das machen die Erwachsenen.")

    if (aktion === "anlegen") {
      const event = String(body.event || "")
      if (!sichtbar(e.app, e.auth, event, {})) throw new NotFoundError("Diesen Termin gibt es nicht (mehr).")
      const id = String(body.id || "")
      const kennung = String(body.kennung || "")
      if (!/^[a-z0-9]{15}$/.test(id) || !/^[0-9a-f]{64}$/.test(kennung)) throw new BadRequestError("Angaben ungültig.")
      platzPruefen(e.app)
      if (event && e.app.countRecords("umfragen", $dbx.hashExp({ event })) >= HOECHSTENS.TERMIN) throw new BadRequestError("Mehr geht bei einem Termin nicht. Bitte erst etwas löschen.")
      if (e.app.countRecords("umfragen", $dbx.hashExp({ family: fam })) >= HOECHSTENS.FAMILIE) throw new BadRequestError("Ihr habt sehr viele Umfragen. Bitte erst alte löschen.")
      const rec = new Record(e.app.findCollectionByNameOrId("umfragen"))
      rec.set("id", id)
      rec.set("family", fam)
      rec.set("event", event)
      rec.set("user", e.auth.id)
      rec.set("kennung", kennung)
      linkSetzen(e.app, rec, body.link)
      rec.set("inhalt", geheimtext(body.inhalt, 8000))
      rec.set("aussen", body.aussen === true)
      rec.set("zeigen", body.zeigen === true)
      rec.set("anonym", body.anonym === true)
      bisSetzen(rec, body.bis)
      e.app.save(rec)
      return e.json(200, { id })
    }

    let rec = null
    try { rec = e.app.findRecordById("umfragen", String(body.id || "")) } catch (_) {}
    if (!rec || rec.getString("family") !== fam || !sichtbar(e.app, e.auth, rec.getString("event"), {})) throw new NotFoundError("Diese Umfrage gibt es nicht mehr.")
    if (aktion === "antworten") {
      if (rec.getBool("beendet")) throw new BadRequestError("Diese Umfrage ist beendet.")
      const inhalt = String(body.inhalt || "")
      if (rec.getBool("anonym")) anonymAntworten(e.app, rec, e.auth.id, scheinWert(body.schein), inhalt)
      else antworten(e.app, rec, { user: e.auth.id }, inhalt)
    } else if (aktion === "aendern") {
      if (body.inhalt !== undefined) rec.set("inhalt", geheimtext(body.inhalt, 8000))
      if (body.link !== undefined) linkSetzen(e.app, rec, body.link)
      if (body.bis !== undefined) bisSetzen(rec, body.bis)
      // Wer schon geantwortet hat, hat gelesen, dass nur die Familie es sieht: dabei bleibt es
      if (body.zeigen === true && !rec.getBool("zeigen") && antwortenVon(e.app, rec.id).some((a) => a.getString("schein"))) throw new BadRequestError(rec.getBool("anonym") ? "Es wurde schon abgestimmt. Dabei stand, dass nur die Familie das Ergebnis sieht." : "Es haben schon Gäste geantwortet. Sie haben gelesen, dass nur die Familie das sieht.")
      for (const f of ["aussen", "zeigen", "beendet"]) if (body[f] !== undefined) rec.set(f, body[f] === true)
      e.app.save(rec)
    } else if (aktion === "loeschen") {
      e.app.delete(rec)
    } else if (aktion === "antwort_weg") {
      if (rec.getBool("anonym")) throw new BadRequestError("Anonyme Stimmen lassen sich nicht einzeln löschen.")
      let a = null
      try { a = e.app.findRecordById("umfrage_antworten", String(body.antwort || "")) } catch (_) {}
      if (a && a.getString("umfrage") === rec.id) {
        e.app.delete(a)
        e.app.save(rec)
      }
    } else throw new BadRequestError("Unbekannte Aktion.")
    return e.json(200, { ok: true })
  },

  // ---------- Gäste: ohne Konto, nur mit dem Link ----------
  vonAussen(app, roh) {
    const weg = () => new NotFoundError("Dieser Link gilt nicht mehr.")
    const kennung = String(roh || "")
    if (!/^[0-9a-f]{64}$/.test(kennung)) throw weg()
    let u = null
    try { u = app.findFirstRecordByFilter("umfragen", "kennung = {:k} && aussen = true && bis > {:j}", { k: kennung, j: lib.zeit() }) } catch (_) {}
    if (!u) throw weg()
    if (u.getString("event")) {
      let t = null
      try { t = app.findRecordById("events", u.getString("event")) } catch (_) {}
      if (!t || t.getString("deleted_at")) throw weg()
    }
    return u
  },

  gastSicht(e) {
    const u = this.vonAussen(e.app, e.request.pathValue("kennung"))
    const antwort = { id: u.id, inhalt: u.getString("inhalt"), beendet: u.getBool("beendet"), zeigen: u.getBool("zeigen"), bis: u.getString("bis"), antworten: [] }
    // Wer sonst geantwortet hat, geht nur heraus, wenn die Familie das so eingestellt hat
    if (u.getBool("anonym")) {
      antwort.anonym = true
      if (antwort.zeigen) {
        antwort.stimmen = zahl(e.app, u.id)
        antwort.antworten = anonymeStimmen(e.app, u.id)
      }
    } else if (antwort.zeigen) antwort.antworten = antwortenVon(e.app, u.id).map((a) => a.getString("inhalt"))
    return e.json(200, antwort)
  },

  gastAntwort(e) {
    const u = this.vonAussen(e.app, e.request.pathValue("kennung"))
    const body = e.requestInfo().body || {}
    const schein = scheinWert(body.schein)
    const inhalt = String(body.inhalt || "")
    if (inhalt && u.getBool("beendet")) throw new BadRequestError("Hier kann man nicht mehr antworten.")
    antworten(e.app, u, { schein }, inhalt)
    return e.json(200, { ok: true })
  },

  aufraeumen(app) {
    for (const r of app.findRecordsByFilter("umfragen", "bis < {:j}", "", 500, 0, { j: lib.zeit() })) {
      try { app.delete(r) } catch (err) { console.log("Umfrage aufräumen:", err) }
    }
  },
}
