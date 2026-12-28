/// <reference path="../pb_data/types.d.ts" />
// Termin auch in einer anderen eigenen Gruppe zeigen: events.geteilt, von der App verschlüsselt wie der Titel.
// - Beim Original steht darin, in welchen Gruppen es noch erscheint (Kennung der Gruppe und der Kopie dort).
// - Bei der Kopie steht nur, dass sie eine ist, nichts über die Herkunft.
// Die Kopie ist ein eigener Termin ihrer Gruppe, mit deren Schlüssel verschlüsselt. Abgleichen tun beide die Handys, die in
// beiden Gruppen sind. Der Server erfährt nicht, was zusammengehört.

migrate((app) => {
  const events = app.findCollectionByNameOrId("events")
  if (!events.fields.getByName("geteilt")) events.fields.add(new TextField({ name: "geteilt", max: 2000 }))
  app.save(events)
}, (app) => {
  const events = app.findCollectionByNameOrId("events")
  events.fields.removeByName("geteilt")
  app.save(events)
})
