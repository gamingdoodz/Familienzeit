/// <reference path="../pb_data/types.d.ts" />
// Bildschirme (Web-Oberfläche, Wandbildschirm): ein Browser wird ein eigenes, unsichtbares Konto der Familie
// (users.bildschirm = true). So bekommt er den Familienschlüssel wie jedes Handy (öffentlicher Schlüssel am Konto),
// und alle Zugriffsregeln gelten unverändert. Gekoppelt wird nur über pb_hooks/bildschirm.pb.js.
// - users.bildschirm: Konto gehört zu einem Bildschirm (keine Person im Kalender, nicht in der Mitgliederliste).
// - users.gekoppelt_von: wer ihn verbunden hat (nur zur Anzeige in der App).
// - kopplungen: offene Kopplungen (10 Minuten), nur der Server liest und schreibt sie.

migrate((app) => {
  const users = app.findCollectionByNameOrId("users")
  if (!users.fields.getByName("bildschirm")) users.fields.add(new BoolField({ name: "bildschirm" }))
  if (!users.fields.getByName("gekoppelt_von")) users.fields.add(new TextField({ name: "gekoppelt_von", max: 15 }))
  // Niemand macht sich selbst zum Bildschirm oder setzt sich beim Anlegen in eine Familie
  users.createRule = '@request.body.family:isset = false && @request.body.role:isset = false && @request.body.bildschirm:isset = false && @request.body.gekoppelt_von:isset = false'
  users.updateRule = 'id = @request.auth.id && @request.body.family:isset = false && @request.body.role:isset = false && @request.body.bildschirm:isset = false && @request.body.gekoppelt_von:isset = false'
  app.save(users)

  let k = null
  try { k = app.findCollectionByNameOrId("kopplungen") } catch (_) {}
  if (!k) {
    k = new Collection({
      type: "base",
      name: "kopplungen",
      listRule: null, viewRule: null, createRule: null, updateRule: null, deleteRule: null,
      fields: [
        { name: "code", type: "text", required: true, min: 8, max: 8 },
        { name: "pub", type: "text", required: true, max: 400 },
        { name: "abhol", type: "text", required: true, max: 64 }, // SHA-256 des Abholgeheimnisses
        { name: "geraet", type: "text", max: 60 },
        { name: "bis", type: "date", required: true },
        { name: "user", type: "text", max: 15 }, // angelegtes Bildschirm-Konto, sobald gekoppelt
        { name: "created", type: "autodate", onCreate: true, onUpdate: false },
      ],
      indexes: ["CREATE UNIQUE INDEX idx_kopplungen_code ON kopplungen (code)"],
    })
    app.save(k)
  }
}, (app) => {
  try { app.delete(app.findCollectionByNameOrId("kopplungen")) } catch (_) {}
  const users = app.findCollectionByNameOrId("users")
  users.fields.removeByName("bildschirm")
  users.fields.removeByName("gekoppelt_von")
  users.createRule = ""
  users.updateRule = 'id = @request.auth.id && @request.body.family:isset = false && @request.body.role:isset = false'
  app.save(users)
})
