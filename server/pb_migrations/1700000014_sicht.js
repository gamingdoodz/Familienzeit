/// <reference path="../pb_data/types.d.ts" />
// „Wer sieht das?“ bei Terminen (z. B. „Geschenk für Lena besorgen“ nicht für Lena).
// - events.sicht: "" = alle, "ich" = nur das Konto in sicht_von, "ohne" = alle außer den Personen in sicht_ohne
//   (und deren Konten). sicht_von setzt nur der Server (pb_hooks/familie.pb.js).
// - Verborgene Termine gibt der Server gar nicht heraus: weder über die Sammlung (Regeln unten) noch über den
//   Abgleich (pb_hooks/abgleich.pb.js). Bildschirme (Web, Wand) sehen nie private Termine.
// - users.bildschirm gibt es eigentlich erst mit den Bildschirmen (1700000013); hier vorsorglich, damit die Regel gilt.

const IN_FAMILIE = '@request.auth.id != "" && @request.auth.family != "" && family = @request.auth.family'
const DARF_SCHREIBEN = IN_FAMILIE + ' && @request.auth.role != "kind"'
const OHNE_WECHSEL = ' && (@request.body.family:isset = false || @request.body.family = family)'
// Ohne "?" gilt bei mehreren Personen: für alle muss es stimmen (keine davon ist mein Konto)
const SICHTBAR = ' && (sicht = "" || (@request.auth.bildschirm != true && ((sicht = "ich" && sicht_von = @request.auth.id) || (sicht = "ohne" && sicht_ohne.user != @request.auth.id))))'
const SICHT_VON_NUR_SERVER = ' && @request.body.sicht_von:isset = false'

migrate((app) => {
  const users = app.findCollectionByNameOrId("users")
  if (!users.fields.getByName("bildschirm")) {
    users.fields.add(new BoolField({ name: "bildschirm" }))
    app.save(users)
  }

  const persons = app.findCollectionByNameOrId("persons")
  const events = app.findCollectionByNameOrId("events")
  if (!events.fields.getByName("sicht")) events.fields.add(new SelectField({ name: "sicht", maxSelect: 1, values: ["ich", "ohne"] }))
  if (!events.fields.getByName("sicht_von")) events.fields.add(new RelationField({ name: "sicht_von", collectionId: users.id, maxSelect: 1, cascadeDelete: false }))
  if (!events.fields.getByName("sicht_ohne")) events.fields.add(new RelationField({ name: "sicht_ohne", collectionId: persons.id, maxSelect: 50, cascadeDelete: false }))
  events.listRule = IN_FAMILIE + SICHTBAR
  events.viewRule = IN_FAMILIE + SICHTBAR
  events.createRule = DARF_SCHREIBEN + SICHT_VON_NUR_SERVER
  events.updateRule = DARF_SCHREIBEN + OHNE_WECHSEL + SICHTBAR + SICHT_VON_NUR_SERVER
  events.deleteRule = DARF_SCHREIBEN + SICHTBAR
  app.save(events)
}, (app) => {
  const events = app.findCollectionByNameOrId("events")
  events.listRule = IN_FAMILIE
  events.viewRule = IN_FAMILIE
  events.createRule = DARF_SCHREIBEN
  events.updateRule = DARF_SCHREIBEN + OHNE_WECHSEL
  events.deleteRule = DARF_SCHREIBEN
  for (const f of ["sicht", "sicht_von", "sicht_ohne"]) events.fields.removeByName(f)
  app.save(events)
})
