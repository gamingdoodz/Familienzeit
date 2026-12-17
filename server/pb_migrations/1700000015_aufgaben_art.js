/// <reference path="../pb_data/types.d.ts" />
// Aufgaben für mehrere Personen: wie sie sich die Aufgabe teilen (tasks.mode).
// "" = jeder für sich (wie bisher), "turns" = abwechselnd (reihum, nur bei Wiederholung), "together" = gemeinsam
// (einer hakt für alle ab, jeder bekommt seinen Haken mit Sternen). Ausrechnen tun das App und Web selbst.

migrate((app) => {
  const tasks = app.findCollectionByNameOrId("tasks")
  if (!tasks.fields.getByName("mode")) {
    tasks.fields.add(new SelectField({ name: "mode", maxSelect: 1, values: ["turns", "together"] }))
    app.save(tasks)
  }
}, (app) => {
  const tasks = app.findCollectionByNameOrId("tasks")
  if (tasks.fields.getByName("mode")) {
    tasks.fields.removeByName("mode")
    app.save(tasks)
  }
})
