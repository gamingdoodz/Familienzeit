/// <reference path="../pb_data/types.d.ts" />
// Schutz vor Überlastung und Datenmüll. Die Bremsen (Anfragen pro Zeit) stehen in Migration 1700000020,
// die Größen in schutz.js.

routerUse((e) => {
  const s = require(`${__hooks}/schutz.js`)
  const gross = s.anfrage(e)
  try {
    return e.next()
  } catch (err) {
    s.abgelehnt(e)
    throw err
  } finally {
    if (gross) s.grossFertig($app)
  }
})

// Neue Konten nur, solange genug Platz ist (Bestehende merken davon nichts)
onRecordCreateRequest((e) => {
  if (require(`${__hooks}/schutz.js`).platz($app) !== "ok") throw new ApiError(507, "Gerade sind keine neuen Konten möglich. Bitte später noch mal.")
  e.next()
}, "users")

onRecordCreateRequest((e) => {
  require(`${__hooks}/schutz.js`).eintrag(e, true)
  e.next()
}, "persons", "events", "templates", "shopping", "tasks", "task_log", "meals", "infos", "notes", "schluessel")

onRecordUpdateRequest((e) => {
  require(`${__hooks}/schutz.js`).eintrag(e, false)
  e.next()
}, "persons", "events", "templates", "shopping", "tasks", "task_log", "meals", "infos", "notes")

// Fotos brauchen am meisten Platz
onRecordUpdateRequest((e) => {
  const s = require(`${__hooks}/schutz.js`)
  if (e.record.getUnsavedFiles("photo").length && s.platz($app) !== "ok") throw new ApiError(507, "Gerade sind keine neuen Fotos möglich. Bitte später noch mal.")
  e.next()
}, "persons")

cronAdd("familienzeit_auffaellig", "* * * * *", () => {
  require(`${__hooks}/schutz.js`).auffaelligSpeichern($app)
})

cronAdd("familienzeit_schutz", "7 * * * *", () => {
  require(`${__hooks}/schutz.js`).aufraeumen($app)
})
