/// <reference path="../pb_data/types.d.ts" />
// „Wer kommt?“ und Abstimmungen, meist an einem Termin, in der Familie und auf Wunsch per Link ohne App.
// Der Server kann nichts davon lesen (siehe pb_hooks/umfrage.pb.js):
// - inhalt (Frage, Termin, Auswahl) und die Antworten sind mit einem Schlüssel verschlossen, der nur im Link steht, und
//   dort hinter dem #, das ein Browser nie mitschickt.
// - link: dieses Geheimnis für die Handys der Familie, verschlossen mit dem Familienschlüssel.
// - kennung: Prüfwert des Geheimnisses, daran findet der Server die Umfrage. aussen = false: der Link gilt nicht.
// - bis: ab dann löscht der Server alles (ein Monatsanfang, damit er den Tag des Termins nicht erfährt).
// Nur der Server liest und schreibt (Regeln null).

const BREMSE = [
  { label: "/api/familienzeit/umfrage/", maxRequests: 60, duration: 60, audience: "" },
  { label: "/u", maxRequests: 60, duration: 60, audience: "" },
]
const abschrift = (r) => ({ label: r.label, maxRequests: r.maxRequests, duration: r.duration, audience: r.audience })
const ohneBremse = (s) => {
  const weg = BREMSE.map((r) => r.label)
  const bleiben = []
  for (const r of s.rateLimits.rules) if (weg.indexOf(r.label) < 0) bleiben.push(abschrift(r))
  return bleiben
}

migrate((app) => {
  const users = app.findCollectionByNameOrId("users")
  const families = app.findCollectionByNameOrId("families")
  const events = app.findCollectionByNameOrId("events")
  const zu = { listRule: null, viewRule: null, createRule: null, updateRule: null, deleteRule: null }
  const zeiten = [
    { name: "created", type: "autodate", onCreate: true, onUpdate: false },
    { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
  ]
  const umfragen = new Collection({
    type: "base",
    name: "umfragen",
    ...zu,
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "event", type: "relation", collectionId: events.id, maxSelect: 1, cascadeDelete: true }, // leer = Abstimmung ohne Termin
      { name: "user", type: "relation", collectionId: users.id, maxSelect: 1 },
      { name: "kennung", type: "text", required: true, pattern: "^[0-9a-f]{64}$" },
      { name: "link", type: "text", required: true, max: 1000 },
      { name: "inhalt", type: "text", required: true, max: 8000 },
      { name: "aussen", type: "bool" },
      { name: "zeigen", type: "bool" },
      { name: "beendet", type: "bool" },
      { name: "bis", type: "date", required: true },
      ...zeiten,
    ],
    indexes: [
      "CREATE UNIQUE INDEX idx_umfragen_kennung ON umfragen (kennung)",
      "CREATE INDEX idx_umfragen_family ON umfragen (family, updated)",
      "CREATE INDEX idx_umfragen_bis ON umfragen (bis)",
    ],
  })
  app.save(umfragen)
  const antworten = new Collection({
    type: "base",
    name: "umfrage_antworten",
    ...zu,
    fields: [
      { name: "family", type: "relation", collectionId: families.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "umfrage", type: "relation", collectionId: umfragen.id, maxSelect: 1, required: true, cascadeDelete: true },
      // Mitglied der Familie oder leer (Gast). Gäste ändern ihre Antwort mit einem Schein, hier steht nur dessen Prüfwert.
      { name: "user", type: "relation", collectionId: users.id, maxSelect: 1, cascadeDelete: true },
      { name: "schein", type: "text", max: 64 },
      { name: "inhalt", type: "text", required: true, max: 1500 },
      ...zeiten,
    ],
    indexes: [
      "CREATE INDEX idx_umfrage_antworten_umfrage ON umfrage_antworten (umfrage)",
      "CREATE UNIQUE INDEX idx_umfrage_antworten_wer ON umfrage_antworten (umfrage, user, schein)",
    ],
  })
  app.save(antworten)
  const s = app.settings()
  s.rateLimits.rules = BREMSE.concat(ohneBremse(s)) // vorn: der erste passende Eintrag gewinnt
  app.save(s)
}, (app) => {
  for (const n of ["umfrage_antworten", "umfragen"]) try { app.delete(app.findCollectionByNameOrId(n)) } catch (_) {}
  const s = app.settings()
  s.rateLimits.rules = ohneBremse(s)
  app.save(s)
})
