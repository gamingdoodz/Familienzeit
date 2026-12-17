/// <reference path="../pb_data/types.d.ts" />
// Ende-zu-Ende-Verschlüsselung pro Familie (siehe pb_hooks/tresor.pb.js).
// - families.schluessel: Kennung des Familienschlüssels (nicht der Schlüssel!), leer = noch nicht verschlüsselt.
// - users.pub: öffentlicher Schlüssel des Handys (zum Weitergeben des Familienschlüssels).
// - schluessel: der Familienschlüssel, eingepackt für ein Handy (art "geraet") oder mit dem Wiederherstellungscode
//   (art "code"). Den Inhalt kann nur das Handy bzw. wer den Code kennt öffnen.
// - Verschlüsselte Textfelder sind länger als lesbare: Höchstlängen angehoben. Zeiten eines Termins und der
//   Geburtstag stehen verschlüsselt in "geheim", darum sind start_at/end_at keine Pflicht mehr.
// - abos.kopie: lesbare Kopie für den Abo-Link (nur wer einen Abo-Link einschaltet, legt sie an).

const IN_FAMILIE = '@request.auth.id != "" && @request.auth.family != "" && family = @request.auth.family'

migrate((app) => {
  const families = app.findCollectionByNameOrId("families")
  if (!families.fields.getByName("schluessel")) families.fields.add(new TextField({ name: "schluessel", max: 32 }))
  families.updateRule = '@request.auth.id != "" && owner = @request.auth.id && (@request.body.owner:isset = false || @request.body.owner = owner) && @request.body.schluessel:isset = false'
  app.save(families)

  const users = app.findCollectionByNameOrId("users")
  if (!users.fields.getByName("pub")) users.fields.add(new TextField({ name: "pub", max: 400 }))
  app.save(users)

  let schluessel = null
  try { schluessel = app.findCollectionByNameOrId("schluessel") } catch (_) {}
  if (!schluessel) {
    schluessel = new Collection({
      type: "base",
      name: "schluessel",
      // Eingepackte Schlüssel fürs Handy darf die Familie sehen (nutzlos ohne den privaten Schlüssel),
      // die Kopie mit dem Wiederherstellungscode nur das eigene Konto.
      listRule: IN_FAMILIE + ' && (art = "geraet" || user = @request.auth.id)',
      viewRule: IN_FAMILIE + ' && (art = "geraet" || user = @request.auth.id)',
      createRule: IN_FAMILIE + ' && (art = "geraet" || user = @request.auth.id)',
      updateRule: null,
      deleteRule: '@request.auth.id != "" && user = @request.auth.id',
      fields: [
        { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
        { name: "user", type: "relation", collectionId: users.id, maxSelect: 1, required: true, cascadeDelete: true },
        { name: "art", type: "select", maxSelect: 1, required: true, values: ["geraet", "code"] },
        { name: "fuer", type: "text", required: true, min: 16, max: 16, pattern: "^[0-9a-f]{16}$" },
        { name: "inhalt", type: "text", required: true, min: 20, max: 600 },
        { name: "von", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
        { name: "created", type: "autodate", onCreate: true, onUpdate: false },
        { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
      ],
      indexes: [
        "CREATE UNIQUE INDEX idx_schluessel_einmal ON schluessel (user, art, fuer)",
        "CREATE INDEX idx_schluessel_family ON schluessel (family)",
      ],
    })
    app.save(schluessel)
  }

  const laenger = (name, felder) => {
    const c = app.findCollectionByNameOrId(name)
    for (const [f, max] of felder) {
      const feld = c.fields.getByName(f)
      if (feld && feld.max < max) feld.max = max
    }
    return c
  }

  const events = laenger("events", [["title", 2000], ["location", 2000], ["note", 6000]])
  if (!events.fields.getByName("geheim")) events.fields.add(new TextField({ name: "geheim", max: 30000 }))
  if (!events.fields.getByName("umgestellt")) events.fields.add(new BoolField({ name: "umgestellt" }))
  for (const f of ["start_at", "end_at"]) events.fields.getByName(f).required = false
  app.save(events)

  app.save(laenger("templates", [["title", 2000], ["location", 2000], ["note", 6000], ["symbol", 400]]))

  const persons = laenger("persons", [["name", 400], ["symbol", 400]])
  if (!persons.fields.getByName("geheim")) persons.fields.add(new TextField({ name: "geheim", max: 2000 }))
  const foto = persons.fields.getByName("photo")
  if (foto && foto.mimeTypes.indexOf("application/octet-stream") < 0) foto.mimeTypes = foto.mimeTypes.concat(["application/octet-stream"])
  app.save(persons)

  app.save(laenger("shopping", [["title", 2000], ["amount", 400], ["category", 400]]))
  app.save(laenger("tasks", [["title", 2000]]))
  app.save(laenger("meals", [["title", 2000], ["ingredients", 6000]]))
  app.save(laenger("infos", [["title", 2000], ["phone", 400], ["note", 12000], ["symbol", 400]]))

  const abos = app.findCollectionByNameOrId("abos")
  if (!abos.fields.getByName("kopie")) abos.fields.add(new JSONField({ name: "kopie", maxSize: 4000000 }))
  if (!abos.fields.getByName("kopie_stand")) abos.fields.add(new TextField({ name: "kopie_stand", max: 64 }))
  app.save(abos)
}, (app) => {
  try { app.delete(app.findCollectionByNameOrId("schluessel")) } catch (_) {}
})
