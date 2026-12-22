/// <reference path="../pb_data/types.d.ts" />
// „Wer sieht das?“ → „Nur für …“: events.sicht "mit" = nur die Personen in sicht_mit (deren Konten) und wer es
// eingestellt hat (sicht_von, setzt der Server). Gegenstück zu "ohne": wer nicht ausdrücklich gewählt ist, sieht nichts
// (auch doppelt angelegte Personen, Bildschirme, neue Mitglieder).

const IN_FAMILIE = '@request.auth.id != "" && @request.auth.family != "" && family = @request.auth.family'
const DARF_SCHREIBEN = IN_FAMILIE + ' && @request.auth.role != "kind"'
const OHNE_WECHSEL = ' && (@request.body.family:isset = false || @request.body.family = family)'
const SICHTBAR = ' && (sicht = "" || (@request.auth.bildschirm != true && ((sicht = "ich" && sicht_von = @request.auth.id) || (sicht = "ohne" && sicht_ohne.user != @request.auth.id) || (sicht = "mit" && (sicht_von = @request.auth.id || sicht_mit.user ?= @request.auth.id)))))'
const SICHT_VON_NUR_SERVER = ' && @request.body.sicht_von:isset = false'

migrate((app) => {
  const persons = app.findCollectionByNameOrId("persons")
  const events = app.findCollectionByNameOrId("events")
  const sicht = events.fields.getByName("sicht")
  if (sicht.values.indexOf("mit") < 0) sicht.values = sicht.values.concat(["mit"])
  if (!events.fields.getByName("sicht_mit")) events.fields.add(new RelationField({ name: "sicht_mit", collectionId: persons.id, maxSelect: 50, cascadeDelete: false }))
  events.listRule = IN_FAMILIE + SICHTBAR
  events.viewRule = IN_FAMILIE + SICHTBAR
  events.createRule = DARF_SCHREIBEN + SICHT_VON_NUR_SERVER
  events.updateRule = DARF_SCHREIBEN + OHNE_WECHSEL + SICHTBAR + SICHT_VON_NUR_SERVER
  events.deleteRule = DARF_SCHREIBEN + SICHTBAR
  app.save(events)
}, (app) => {
  const alt = ' && (sicht = "" || (@request.auth.bildschirm != true && ((sicht = "ich" && sicht_von = @request.auth.id) || (sicht = "ohne" && sicht_ohne.user != @request.auth.id))))'
  const events = app.findCollectionByNameOrId("events")
  events.listRule = IN_FAMILIE + alt
  events.viewRule = IN_FAMILIE + alt
  events.updateRule = DARF_SCHREIBEN + OHNE_WECHSEL + alt + SICHT_VON_NUR_SERVER
  events.deleteRule = DARF_SCHREIBEN + alt
  events.fields.removeByName("sicht_mit")
  app.save(events)
})
