/// <reference path="../pb_data/types.d.ts" />
// Abo-Links (Chat 19): geheimer Link pro Konto für die ganze Familie oder eine Person,
// damit andere Kalender-Apps die Termine als ICS-Feed abonnieren können.
// Nur der Server liest und schreibt (Regeln null), die App geht über /api/familienzeit/abo.

migrate((app) => {
  const users = app.findCollectionByNameOrId("users")
  const families = app.findCollectionByNameOrId("families")
  const persons = app.findCollectionByNameOrId("persons")
  const abos = new Collection({
    type: "base",
    name: "abos",
    listRule: null,
    viewRule: null,
    createRule: null,
    updateRule: null,
    deleteRule: null,
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "user", type: "relation", collectionId: users.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "person", type: "relation", collectionId: persons.id, maxSelect: 1, cascadeDelete: true },
      { name: "token", type: "text", required: true, min: 32, max: 64 },
      { name: "abgerufen", type: "date" },
      { name: "created", type: "autodate", onCreate: true, onUpdate: false },
      { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
    ],
    indexes: [
      "CREATE UNIQUE INDEX idx_abos_token ON abos (token)",
      "CREATE INDEX idx_abos_user ON abos (user)",
    ],
  })
  app.save(abos)
}, (app) => {
  try { app.delete(app.findCollectionByNameOrId("abos")) } catch (_) {}
})
