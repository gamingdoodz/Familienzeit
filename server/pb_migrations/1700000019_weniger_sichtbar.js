/// <reference path="../pb_data/types.d.ts" />
// Zweite Stufe der Verschlüsselung: Der Server sieht noch weniger (siehe pb_hooks/tresor.pb.js, lib.js GEHEIM2).
// - families.stufe: 2 = auch Personen, Fälligkeit, Tage, Vorlagen-Zeiten und „wer hat eingetragen“ kommen verschlüsselt.
//   Startet von selbst, sobald alle in der Familie eine App haben, die das kann.
// - users.kann: höchste Stufe, die die App dieses Kontos kann. users.alt_zuletzt: wann zuletzt eine ältere App mit
//   diesem Konto da war (zweites Handy).
// - Das zweite Bündel steht bei Terminen in "geheim2", sonst in "geheim" (gab es dort noch nicht, ältere Apps lesen es mit).
// - events.geaendert: wer zuletzt geändert hat, verschlüsselt.
// - offen: Felder, die eine ältere App trotz Stufe 2 lesbar geschickt hat. Sie gelten vor dem Bündel, bis das nächste
//   Handy mit neuer App den Eintrag wieder verschlüsselt.

const IN_FAMILIE = '@request.auth.id != "" && @request.auth.family != "" && family = @request.auth.family'

migrate((app) => {
  const mit = (name, felder) => {
    const c = app.findCollectionByNameOrId(name)
    for (const f of felder) if (!c.fields.getByName(f.name)) c.fields.add(f)
    return c
  }
  const users = mit("users", [new NumberField({ name: "kann", onlyInt: true, min: 0 }), new DateField({ name: "alt_zuletzt" })])
  for (const regel of ["createRule", "updateRule"]) {
    for (const f of ["kann", "alt_zuletzt"]) if (users[regel].indexOf(f + ":isset") < 0) users[regel] += ` && @request.body.${f}:isset = false`
  }
  app.save(users)

  const families = mit("families", [new NumberField({ name: "stufe", onlyInt: true, min: 0 })])
  for (const regel of ["createRule", "updateRule"]) {
    if (families[regel].indexOf("stufe:isset") < 0) families[regel] += " && @request.body.stufe:isset = false"
  }
  app.save(families)

  const offen = () => new TextField({ name: "offen", max: 300 })
  app.save(mit("events", [new TextField({ name: "geheim2", max: 10000 }), new TextField({ name: "geaendert", max: 300 }), offen()]))
  for (const n of ["templates", "tasks", "task_log", "meals", "shopping", "infos"]) {
    const c = mit(n, [new TextField({ name: "geheim", max: 10000 }), offen()])
    // Tag steht dann verschlüsselt im Bündel
    if (n === "task_log" || n === "meals") {
      const tag = c.fields.getByName("day")
      tag.required = false
      tag.min = 0
      tag.pattern = "^(\\d{4}-\\d{2}-\\d{2})?$"
    }
    // Haken nachträglich verschlüsseln: nur Erwachsene, Aufgabe und Sterne bleiben fest
    if (n === "task_log") c.updateRule = IN_FAMILIE + ' && @request.auth.role != "kind" && @request.body.family:isset = false && @request.body.task:isset = false && @request.body.stars:isset = false'
    app.save(c)
  }
}, (app) => {
  // Zurück nur, solange keine Familie auf Stufe 2 ist (sonst gingen Angaben verloren)
  if (app.countRecords("families", $dbx.exp("stufe > 1"))) throw new Error("Es gibt schon Familien auf Stufe 2.")
  const ohne = (name, felder) => {
    const c = app.findCollectionByNameOrId(name)
    for (const f of felder) c.fields.removeByName(f)
    return c
  }
  const regeln = (c, felder) => {
    for (const regel of ["createRule", "updateRule"]) for (const f of felder) c[regel] = c[regel].replace(` && @request.body.${f}:isset = false`, "")
    app.save(c)
  }
  const users = app.findCollectionByNameOrId("users")
  regeln(users, ["kann", "alt_zuletzt"])
  app.save(ohne("users", ["kann", "alt_zuletzt"]))
  regeln(app.findCollectionByNameOrId("families"), ["stufe"])
  app.save(ohne("families", ["stufe"]))
  app.save(ohne("events", ["geheim2", "geaendert", "offen"]))
  for (const n of ["templates", "tasks", "task_log", "meals", "shopping", "infos"]) {
    const c = ohne(n, ["geheim", "offen"])
    if (n === "task_log") c.updateRule = null
    app.save(c)
  }
})
