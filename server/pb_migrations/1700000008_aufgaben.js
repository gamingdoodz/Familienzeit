/// <reference path="../pb_data/types.d.ts" />
// Aufgaben und Ämtchen: Erwachsene legen Aufgaben an (einmalig oder wiederkehrend, mit Sternen),
// erledigt wird über Einträge in task_log (pro Aufgabe, Tag und Person). Abhaken dürfen auch Kinder.

const IN_FAMILIE = '@request.auth.id != "" && @request.auth.family != "" && family = @request.auth.family'
const DARF_SCHREIBEN = IN_FAMILIE + ' && @request.auth.role != "kind"'
const OHNE_WECHSEL = ' && (@request.body.family:isset = false || @request.body.family = family)'

migrate((app) => {
  try { app.findCollectionByNameOrId("tasks"); return } catch (_) {}
  const families = app.findCollectionByNameOrId("families")
  const users = app.findCollectionByNameOrId("users")
  const persons = app.findCollectionByNameOrId("persons")
  const tasks = new Collection({
    type: "base",
    name: "tasks",
    listRule: IN_FAMILIE,
    viewRule: IN_FAMILIE,
    createRule: DARF_SCHREIBEN,
    updateRule: DARF_SCHREIBEN + OHNE_WECHSEL,
    deleteRule: DARF_SCHREIBEN,
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "title", type: "text", required: true, min: 1, max: 120 },
      { name: "persons", type: "relation", collectionId: persons.id, maxSelect: 20, cascadeDelete: false },
      // Tag "yyyy-MM-dd" (bei Wiederholung der erste Tag), leer = ohne Datum
      { name: "due", type: "text", max: 10 },
      // "" einmalig, "daily", "weekdays" (Mo–Fr), "weekly"
      { name: "repeat", type: "text", max: 20 },
      { name: "stars", type: "number", min: 0, max: 5, onlyInt: true },
      { name: "created_by", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      { name: "created", type: "autodate", onCreate: true, onUpdate: false },
      { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
    ],
    indexes: ["CREATE INDEX idx_tasks_family_updated ON tasks (family, updated)"],
  })
  app.save(tasks)

  const KANN_ABHAKEN = IN_FAMILIE + ' && task.family = family'
  const log = new Collection({
    type: "base",
    name: "task_log",
    listRule: IN_FAMILIE,
    viewRule: IN_FAMILIE,
    createRule: KANN_ABHAKEN,
    updateRule: null,
    // Kinder nehmen nur ihre eigenen Haken zurück
    deleteRule: IN_FAMILIE + ' && (@request.auth.role != "kind" || created_by = @request.auth.id)',
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "task", type: "relation", collectionId: tasks.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "person", type: "relation", collectionId: persons.id, maxSelect: 1, cascadeDelete: false },
      { name: "day", type: "text", required: true, min: 10, max: 10, pattern: "^\\d{4}-\\d{2}-\\d{2}$" },
      { name: "stars", type: "number", min: 0, max: 5, onlyInt: true },
      { name: "created_by", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      { name: "created", type: "autodate", onCreate: true, onUpdate: false },
      { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
    ],
    indexes: ["CREATE INDEX idx_task_log_family_updated ON task_log (family, updated)"],
  })
  app.save(log)
}, (app) => {
  try { app.delete(app.findCollectionByNameOrId("task_log")) } catch (_) {}
  try { app.delete(app.findCollectionByNameOrId("tasks")) } catch (_) {}
})
