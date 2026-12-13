/// <reference path="../pb_data/types.d.ts" />
// Datenmodell FamilienZeit (Version 1).
// Grundregel: Jeder Nutzer gehört zu höchstens einer Familie (users.family) und hat dort eine Rolle (users.role).
// Beides setzt nur der Server (pb_hooks), nie die App. Alle Familiendaten tragen ein Feld "family".
// So sieht niemand Daten einer fremden Familie, und Kinder dürfen nur ansehen.

const IN_FAMILIE = '@request.auth.id != "" && @request.auth.family != "" && family = @request.auth.family'
const DARF_SCHREIBEN = IN_FAMILIE + ' && @request.auth.role != "kind"'
// beim Ändern darf die Familie nicht gewechselt werden
const OHNE_WECHSEL = ' && (@request.body.family:isset = false || @request.body.family = family)'

const zeiten = () => [
  { name: "created", type: "autodate", onCreate: true, onUpdate: false },
  { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
]

migrate((app) => {
  const users = app.findCollectionByNameOrId("users")

  // ---------- Familien ----------
  const families = new Collection({
    type: "base",
    name: "families",
    listRule: '@request.auth.id != "" && id = @request.auth.family',
    viewRule: '@request.auth.id != "" && id = @request.auth.family',
    // Gründen nur ohne Familie; Ersteller-Rolle und Verknüpfung setzt der Hook
    createRule: '@request.auth.id != "" && @request.auth.family = "" && owner = @request.auth.id',
    updateRule: '@request.auth.id != "" && owner = @request.auth.id && (@request.body.owner:isset = false || @request.body.owner = owner)',
    deleteRule: '@request.auth.id != "" && owner = @request.auth.id',
    fields: [
      { name: "name", type: "text", required: true, min: 1, max: 60 },
      { name: "owner", type: "relation", collectionId: users.id, maxSelect: 1, required: true, cascadeDelete: false },
      { name: "state", type: "text", max: 2 }, // Bundesland für Ferien und Feiertage, z. B. "NW"
      ...zeiten(),
    ],
  })
  app.save(families)

  // ---------- Nutzer: Name, Familie, Rolle ----------
  users.fields.add(new RelationField({ name: "family", collectionId: families.id, maxSelect: 1, cascadeDelete: false }))
  users.fields.add(new SelectField({ name: "role", maxSelect: 1, values: ["ersteller", "erwachsener", "kind"] }))
  // Name gibt es schon im Standard-Nutzer; Länge begrenzen
  const nameFeld = users.fields.getByName("name")
  if (nameFeld) nameFeld.max = 60
  // Nutzer sehen sich selbst und die Mitglieder der eigenen Familie (ohne E-Mail, emailVisibility bleibt aus)
  users.listRule = '@request.auth.id != "" && (id = @request.auth.id || (family != "" && family = @request.auth.family))'
  users.viewRule = users.listRule
  users.createRule = ""
  users.updateRule = 'id = @request.auth.id && @request.body.family:isset = false && @request.body.role:isset = false'
  users.deleteRule = 'id = @request.auth.id'
  app.save(users)

  // ---------- Personen (auch ohne Handy, z. B. kleine Kinder) ----------
  const persons = new Collection({
    type: "base",
    name: "persons",
    listRule: IN_FAMILIE,
    viewRule: IN_FAMILIE,
    createRule: DARF_SCHREIBEN,
    updateRule: DARF_SCHREIBEN + OHNE_WECHSEL,
    deleteRule: DARF_SCHREIBEN,
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "name", type: "text", required: true, min: 1, max: 40 },
      { name: "color", type: "text", max: 9, pattern: "^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$" },
      { name: "symbol", type: "text", max: 40 },
      { name: "photo", type: "file", maxSelect: 1, maxSize: 2097152, mimeTypes: ["image/jpeg", "image/png", "image/webp"], thumbs: ["200x200"] },
      { name: "birthday", type: "date" },
      // verknüpftes Konto, falls die Person die App selbst nutzt
      { name: "user", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      { name: "sort", type: "number", onlyInt: true },
      ...zeiten(),
    ],
    indexes: ["CREATE INDEX idx_persons_family_updated ON persons (family, updated)"],
  })
  app.save(persons)

  // ---------- Termine ----------
  const events = new Collection({
    type: "base",
    name: "events",
    listRule: IN_FAMILIE,
    viewRule: IN_FAMILIE,
    createRule: DARF_SCHREIBEN,
    updateRule: DARF_SCHREIBEN + OHNE_WECHSEL,
    deleteRule: DARF_SCHREIBEN,
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "title", type: "text", required: true, min: 1, max: 120 },
      { name: "start_at", type: "date", required: true },
      { name: "end_at", type: "date", required: true },
      { name: "all_day", type: "bool" },
      { name: "persons", type: "relation", collectionId: persons.id, maxSelect: 50, cascadeDelete: false },
      { name: "brings", type: "relation", collectionId: persons.id, maxSelect: 1, cascadeDelete: false },
      { name: "picks_up", type: "relation", collectionId: persons.id, maxSelect: 1, cascadeDelete: false },
      { name: "location", type: "text", max: 200 },
      { name: "note", type: "text", max: 1000 },
      { name: "repeat", type: "select", maxSelect: 1, values: ["daily", "weekly", "biweekly", "monthly", "yearly"] },
      { name: "repeat_until", type: "date" },
      // einzelne ausgelassene Wiederholungen, Liste von Datumswerten "2026-12-24"
      { name: "skip_dates", type: "json", maxSize: 20000 },
      // Erinnerungen in Minuten vor Beginn, z. B. [10, 1440]
      { name: "reminders", type: "json", maxSize: 2000 },
      { name: "countdown", type: "bool" },
      { name: "time_zone", type: "text", max: 40 },
      // Papierkorb: gesetzt = gelöscht, nach 30 Tagen räumt der Server endgültig auf
      { name: "deleted_at", type: "date" },
      { name: "created_by", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      { name: "updated_by", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      ...zeiten(),
    ],
    indexes: [
      "CREATE INDEX idx_events_family_updated ON events (family, updated)",
      "CREATE INDEX idx_events_family_start ON events (family, start_at)",
    ],
  })
  app.save(events)

  // ---------- Vorlagen für häufige Termine ----------
  const templates = new Collection({
    type: "base",
    name: "templates",
    listRule: IN_FAMILIE,
    viewRule: IN_FAMILIE,
    createRule: DARF_SCHREIBEN,
    updateRule: DARF_SCHREIBEN + OHNE_WECHSEL,
    deleteRule: DARF_SCHREIBEN,
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "title", type: "text", required: true, min: 1, max: 120 },
      { name: "duration_min", type: "number", onlyInt: true, min: 0, max: 100000 },
      { name: "all_day", type: "bool" },
      { name: "persons", type: "relation", collectionId: persons.id, maxSelect: 50, cascadeDelete: false },
      { name: "location", type: "text", max: 200 },
      { name: "note", type: "text", max: 1000 },
      { name: "reminders", type: "json", maxSize: 2000 },
      ...zeiten(),
    ],
    indexes: ["CREATE INDEX idx_templates_family_updated ON templates (family, updated)"],
  })
  app.save(templates)

  // ---------- Einladungen: nur Ersteller, einmal gültig, 48 Stunden ----------
  const invites = new Collection({
    type: "base",
    name: "invites",
    listRule: IN_FAMILIE + ' && @request.auth.role = "ersteller"',
    viewRule: IN_FAMILIE + ' && @request.auth.role = "ersteller"',
    // Code und Ablauf setzt der Hook, die App wählt nur die Rolle
    createRule: IN_FAMILIE + ' && @request.auth.role = "ersteller"',
    updateRule: null,
    deleteRule: IN_FAMILIE + ' && @request.auth.role = "ersteller"',
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "code", type: "text", max: 20 },
      { name: "role", type: "select", maxSelect: 1, required: true, values: ["erwachsener", "kind"] },
      { name: "expires", type: "date" },
      { name: "used_at", type: "date" },
      { name: "used_by", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      { name: "created_by", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      ...zeiten(),
    ],
    indexes: ["CREATE UNIQUE INDEX idx_invites_code ON invites (code) WHERE code != ''"],
  })
  app.save(invites)

  // ---------- Löschliste für den sparsamen Abgleich ----------
  // Endgültig gelöschte Einträge stehen hier, damit Handys sie beim nächsten Abgleich auch entfernen.
  const tombstones = new Collection({
    type: "base",
    name: "tombstones",
    listRule: IN_FAMILIE,
    viewRule: IN_FAMILIE,
    createRule: null,
    updateRule: null,
    deleteRule: null,
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "coll", type: "text", required: true, max: 30 },
      { name: "record", type: "text", required: true, max: 30 },
      ...zeiten(),
    ],
    indexes: ["CREATE INDEX idx_tombstones_family_updated ON tombstones (family, updated)"],
  })
  app.save(tombstones)

  // ---------- Einstellungen: sparsam und sicher ----------
  const s = app.settings()
  s.meta.appName = "FamilienZeit"
  s.meta.hideControls = true // Sammlungen nur über Migrationen im Repo ändern
  s.batch.enabled = true // Abgleich mehrerer Änderungen in einem Aufruf
  s.batch.maxRequests = 100
  s.batch.timeout = 5
  s.rateLimits.enabled = true
  s.trustedProxy.headers = ["X-Forwarded-For"] // läuft hinter Caddy
  s.trustedProxy.useLeftmostIP = false
  s.logs.maxDays = 3
  s.logs.minLevel = 4 // nur Warnungen und Fehler, kein Protokoll jeder Anfrage
  s.logs.logIP = false
  // tägliche Sicherung auf dem Server (03:47 UTC, nach der Spiel-Sicherung), 7 Stück aufheben
  s.backups.cron = "47 3 * * *"
  s.backups.cronMaxKeep = 7
  app.save(s)
}, (app) => {
  for (const n of ["tombstones", "invites", "templates", "events", "persons"]) {
    try { app.delete(app.findCollectionByNameOrId(n)) } catch (_) {}
  }
  const users = app.findCollectionByNameOrId("users")
  users.fields.removeByName("family")
  users.fields.removeByName("role")
  app.save(users)
  try { app.delete(app.findCollectionByNameOrId("families")) } catch (_) {}
})
