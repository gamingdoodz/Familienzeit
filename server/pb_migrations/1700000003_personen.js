/// <reference path="../pb_data/types.d.ts" />
// Personen (Chat 7): Fotos nur für die eigene Familie (geschützt, Abruf mit Datei-Token),
// und jedes Mitglied mit App bekommt eine eigene Person im Kalender.

migrate((app) => {
  const persons = app.findCollectionByNameOrId("persons")
  const foto = persons.fields.getByName("photo")
  foto.protected = true
  foto.maxSize = 1048576
  foto.thumbs = ["96x96"]
  app.save(persons)

  // Bestehende Mitglieder ohne Person nachtragen
  const lib = require(`${__hooks}/lib.js`)
  const nutzer = app.findRecordsByFilter("users", "family != ''", "", 0, 0)
  for (const u of nutzer) lib.personFuerMitglied(app, u)
}, (app) => {
  const persons = app.findCollectionByNameOrId("persons")
  const foto = persons.fields.getByName("photo")
  foto.protected = false
  foto.maxSize = 2097152
  foto.thumbs = ["200x200"]
  app.save(persons)
})
