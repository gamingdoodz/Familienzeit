/// <reference path="../pb_data/types.d.ts" />
// Essensplan: was es an welchem Tag gibt (Frühstück, Mittag, Abend), mit Zutaten für die Einkaufsliste.
// Sehen darf die ganze Familie, ändern nur Erwachsene. created_by setzt der Server.

const IN_FAMILIE = '@request.auth.id != "" && @request.auth.family != "" && family = @request.auth.family'
const DARF_SCHREIBEN = IN_FAMILIE + ' && @request.auth.role != "kind"'
const OHNE_WECHSEL = ' && (@request.body.family:isset = false || @request.body.family = family)'

migrate((app) => {
  try { app.findCollectionByNameOrId("meals"); return } catch (_) {}
  const families = app.findCollectionByNameOrId("families")
  const users = app.findCollectionByNameOrId("users")
  const meals = new Collection({
    type: "base",
    name: "meals",
    listRule: IN_FAMILIE,
    viewRule: IN_FAMILIE,
    createRule: DARF_SCHREIBEN,
    updateRule: DARF_SCHREIBEN + OHNE_WECHSEL,
    deleteRule: DARF_SCHREIBEN,
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "day", type: "text", required: true, min: 10, max: 10, pattern: "^\\d{4}-\\d{2}-\\d{2}$" },
      // "frueh", "mittag", "abend"
      { name: "slot", type: "text", max: 10 },
      { name: "title", type: "text", required: true, min: 1, max: 120 },
      { name: "ingredients", type: "text", max: 1000 },
      { name: "created_by", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      { name: "created", type: "autodate", onCreate: true, onUpdate: false },
      { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
    ],
    indexes: ["CREATE INDEX idx_meals_family_updated ON meals (family, updated)"],
  })
  app.save(meals)
}, (app) => {
  try { app.delete(app.findCollectionByNameOrId("meals")) } catch (_) {}
})
