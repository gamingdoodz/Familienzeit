/// <reference path="../pb_data/types.d.ts" />
// Vorlagen (Chat 11): feste Uhrzeit, Symbol, Bringen/Abholen, Wiederholung und Reihenfolge.
// start_time ist eine Uhrzeit ohne Datum ("15:30"), gilt in jeder Zeitzone gleich.

migrate((app) => {
  const templates = app.findCollectionByNameOrId("templates")
  const persons = app.findCollectionByNameOrId("persons")
  const neu = [
    new TextField({ name: "symbol", max: 40 }),
    new TextField({ name: "start_time", max: 5, pattern: "^(([01][0-9]|2[0-3]):[0-5][0-9])?$" }),
    new RelationField({ name: "brings", collectionId: persons.id, maxSelect: 1, cascadeDelete: false }),
    new RelationField({ name: "picks_up", collectionId: persons.id, maxSelect: 1, cascadeDelete: false }),
    new SelectField({ name: "repeat", maxSelect: 1, values: ["daily", "weekly", "biweekly", "monthly", "yearly"] }),
    new NumberField({ name: "sort", onlyInt: true }),
  ]
  for (const f of neu) {
    if (!templates.fields.getByName(f.name)) templates.fields.add(f)
  }
  app.save(templates)
}, (app) => {
  const templates = app.findCollectionByNameOrId("templates")
  for (const n of ["symbol", "start_time", "brings", "picks_up", "repeat", "sort"]) templates.fields.removeByName(n)
  app.save(templates)
})
