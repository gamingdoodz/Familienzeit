/// <reference path="../pb_data/types.d.ts" />
// Sperren: Der Ersteller sperrt ein Mitglied und lässt es später ohne neue Einladung wieder herein.
// Gesperrte sind nicht mehr in der Familie (users.family leer), darum gelten alle Zugriffsregeln ohne Ausnahme.
// Hier steht nur, was zum Zurückholen nötig ist. Lesen und schreiben nur pb_hooks/familie.pb.js und lib.js.
// - role, person: Rolle und Person im Kalender von vorher
// - wegen: Bildschirm, der mitgesperrt ist, weil dieses Mitglied ihn verbunden hat (sonst leer)

migrate((app) => {
  const c = new Collection({
    type: "base",
    name: "sperren",
    listRule: null, viewRule: null, createRule: null, updateRule: null, deleteRule: null,
    fields: [
      { name: "family", type: "relation", collectionId: app.findCollectionByNameOrId("families").id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "user", type: "relation", collectionId: app.findCollectionByNameOrId("users").id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "role", type: "text", max: 20 },
      { name: "person", type: "text", max: 15 },
      { name: "wegen", type: "text", max: 15 },
      { name: "created", type: "autodate", onCreate: true, onUpdate: false },
    ],
    indexes: [
      "CREATE UNIQUE INDEX idx_sperren_familie_konto ON sperren (family, user)",
      "CREATE INDEX idx_sperren_konto ON sperren (user)",
    ],
  })
  app.save(c)
}, (app) => {
  app.delete(app.findCollectionByNameOrId("sperren"))
})
