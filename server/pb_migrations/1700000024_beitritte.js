/// <reference path="../pb_data/types.d.ts" />
// Beitritt bestätigen: Wer eine Einladung einlöst, wartet, bis der Ersteller zustimmt. Bis dahin ist die Person nicht in
// der Familie (users.family leer), darum gelten alle Zugriffsregeln ohne Ausnahme und es gibt keinen Schlüssel.
// Lesen und schreiben nur pb_hooks/familie.pb.js und lib.js. Je Konto höchstens eine Anfrage.
// - families.beitritt_frei: Ersteller will nicht gefragt werden (ab Werk aus, also wird gefragt)

migrate((app) => {
  const familien = app.findCollectionByNameOrId("families")
  const c = new Collection({
    type: "base",
    name: "beitritte",
    listRule: null, viewRule: null, createRule: null, updateRule: null, deleteRule: null,
    fields: [
      { name: "family", type: "relation", collectionId: familien.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "user", type: "relation", collectionId: app.findCollectionByNameOrId("users").id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "role", type: "text", max: 20 },
      { name: "created", type: "autodate", onCreate: true, onUpdate: false },
    ],
    indexes: [
      "CREATE UNIQUE INDEX idx_beitritte_konto ON beitritte (user)",
      "CREATE INDEX idx_beitritte_familie ON beitritte (family)",
    ],
  })
  app.save(c)
  familien.fields.add(new BoolField({ name: "beitritt_frei" }))
  app.save(familien)
}, (app) => {
  const familien = app.findCollectionByNameOrId("families")
  familien.fields.removeByName("beitritt_frei")
  app.save(familien)
  app.delete(app.findCollectionByNameOrId("beitritte"))
})
