# `:vgls:common:fixture:api`

> The benchmark Fixture's constants and value types: what every other fixture module agrees on.

The Fixture is the generated, deterministic content the benchmark build ships and measures. This module
holds only what can be read without generating anything: no Room, Android or generator code.

| Piece | Role |
|---|---|
| `FixtureConstants` | Seed, fixed clock, counts, database names, sheet parts, the IGDB cover URL pattern |
| `FixtureCatalog` and its row types | The Fixture's logical content, in model terms |
| `FixtureRequestResolver` | Answers "which bundled file serves this request?" from `index.json` |
| `ScrollTargets`, `paging/SheetPaging` | Targets and viewer-control waiting the benchmark Scenarios use |
| `restore/BenchmarkBroadcast` | Parses what `am broadcast` prints for restore and reset; `FixtureHashRecorder` |

## Module facts

- **Plugin:** `sage.jvm`; **Target:** JVM; **Source set:** `src/main/kotlin`.
- **Dependencies:** none (JUnit 4 in tests).
- **Tests:** `BenchmarkBroadcastTest`; the rest of the Fixture's tests are in `:vgls:common:fixture:real`,
  which can generate a catalog.
