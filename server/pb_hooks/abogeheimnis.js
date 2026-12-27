// Abo-Links, deren Geheimnis der Server nicht kennt (wird mit require von abo.pb.js geladen, ist selbst kein Hook).
// Aus dem Geheimnis in der Adresse entstehen zwei unabhängige Werte (gleiche Rechnung in Abo.kt):
// - kennung = SHA-256("FamilienZeit-Abo-Kennung:" + geheimnis): steht in der Datenbank, daran erkennt der Server den Link.
// - schluessel = die ersten 32 Zeichen von SHA-256("FamilienZeit-Abo-Schluessel:" + geheimnis): steht nirgends, öffnet die
//   Kopie (AES-256-GCM, Base64 aus Nonce und Geheimtext, das Format von $security.decrypt).

const kennung = (geheimnis) => $security.sha256("FamilienZeit-Abo-Kennung:" + geheimnis)
const schluessel = (geheimnis) => $security.sha256("FamilienZeit-Abo-Schluessel:" + geheimnis).slice(0, 32)

const TAG = 24 * 3600 * 1000

function personPruefen(app, fam, person) {
  let p = null
  try { p = app.findRecordById("persons", person) } catch (_) {}
  if (!p || p.getString("family") !== fam) throw new BadRequestError("Person gehört nicht zu dieser Familie.")
}

function platzPruefen(app, user) {
  if (app.countRecords("abos", $dbx.hashExp({ user })) >= 20) throw new BadRequestError("Höchstens 20 Abo-Links. Bitte einen alten abschalten.")
}

// Ablauf aus der Anfrage: leer = ohne Ende
function bisSetzen(rec, roh) {
  const text = String(roh || "")
  if (!text) { rec.set("bis", ""); return }
  const t = Date.parse(text.replace(" ", "T"))
  if (isNaN(t) || t <= Date.now() || t > Date.now() + 3700 * TAG) throw new BadRequestError("Ablaufdatum ungültig.")
  rec.set("bis", new Date(t).toISOString().replace("T", " "))
}

function linkSetzen(rec, verschluesselt, roh) {
  const link = String(roh || "")
  if (!link || link.length > 2000 || (verschluesselt && link.indexOf("fz1:") !== 0)) throw new BadRequestError("Link ungültig.")
  rec.set("link", link)
}

function inhaltSetzen(rec, body) {
  const inhalt = String(body.inhalt || "")
  if (inhalt.length > 5000000) throw new BadRequestError("Zu viele Termine für den Abo-Link.")
  if (inhalt && (inhalt.length < 40 || !/^[A-Za-z0-9+/=]+$/.test(inhalt))) throw new BadRequestError("Kopie ungültig.")
  rec.set("inhalt", inhalt)
  rec.set("kopie_stand", String(body.stand || "").slice(0, 64))
}

function kennungSetzen(rec, roh) {
  const k = String(roh || "")
  if (!/^[0-9a-f]{64}$/.test(k)) throw new BadRequestError("Link ungültig.")
  rec.set("kennung", k)
}

module.exports = {
  AKTIONEN: ["anlegen", "inhalt", "erneuern", "umstellen", "merken", "ablauf", "sperren"],
  kennung,
  personPruefen,
  platzPruefen,

  bisMs(rec) {
    const t = Date.parse(rec.getString("bis").replace(" ", "T"))
    return isNaN(t) ? null : t
  },

  // Kopie der Termine für diese eine Antwort öffnen. null = noch keine da (oder nicht zu öffnen).
  kopieOeffnen(abo, geheimnis) {
    try {
      const inhalt = abo.getString("inhalt")
      if (inhalt) return JSON.parse($security.decrypt(inhalt, schluessel(geheimnis)))
      return JSON.parse(abo.getString("kopie") || "null") // noch nicht umgestellt
    } catch (_) {
      return null
    }
  },

  ausfuehren(e, fam, aktion, body) {
    const verschluesselt = !!e.app.findRecordById("families", fam).getString("schluessel")
    let rec = null
    if (aktion === "anlegen") {
      const person = String(body.person || "")
      if (person) personPruefen(e.app, fam, person)
      platzPruefen(e.app, e.auth.id)
      rec = new Record(e.app.findCollectionByNameOrId("abos"))
      rec.set("family", fam)
      rec.set("user", e.auth.id)
      rec.set("person", person)
      bisSetzen(rec, body.bis)
    } else {
      try { rec = e.app.findRecordById("abos", String(body.id || "")) } catch (_) {}
      if (!rec || rec.getString("user") !== e.auth.id || rec.getString("family") !== fam) throw new NotFoundError("Diesen Abo-Link gibt es nicht.")
    }
    if (aktion === "sperren") {
      e.app.delete(rec)
      return e.json(200, { ok: true })
    }
    const alt = !!rec.getString("token")
    if (alt && ["inhalt", "merken", "ablauf"].indexOf(aktion) >= 0) throw new BadRequestError("Dieser Abo-Link wird erst umgestellt.")
    if (aktion === "umstellen") {
      if (!alt) return e.json(200, { id: rec.id }) // ein anderes eigenes Handy war schneller
      if (String(body.kennung || "") !== kennung(rec.getString("token"))) throw new BadRequestError("Link ungültig.")
    }
    if (aktion === "anlegen" || aktion === "erneuern" || aktion === "umstellen") {
      kennungSetzen(rec, body.kennung)
      linkSetzen(rec, verschluesselt, body.link)
      inhaltSetzen(rec, body)
      rec.set("token", "")
      rec.set("kopie", null)
      if (aktion === "erneuern") rec.set("abgerufen", "")
    } else if (aktion === "inhalt") inhaltSetzen(rec, body)
    else if (aktion === "merken") linkSetzen(rec, verschluesselt, body.link)
    else if (aktion === "ablauf") bisSetzen(rec, body.bis)
    e.app.save(rec)
    return e.json(200, { id: rec.id })
  },
}
