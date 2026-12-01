# `:vgls:common:fixture:database:real`

> Writes the Fixture into the app's Room databases and onto disk, and publishes the result to the benchmark build.

| Piece | Role |
|---|---|
| `FixtureDatabaseWriter` | Writes the catalog and user-content databases through the app's own Room classes |
| `FixtureFileWriter`, `FixtureManifest` | Writes the PDFs, JPEGs, `index.json` and the manifest |
| `generateFixtureDatabases`, `generateFixtureFiles` | Gradle tasks (cacheable) running the generators |
| `fixtureDatabases`, `fixtureFiles` | Consumable configurations `:apps:android` wires into the benchmark variant's assets |

## Module facts

- **Plugin:** `sage.jvm`; **Target:** JVM; **Source set:** `src/main/kotlin`.
- **Dependencies:** `:vgls:common:fixture:api` and `:real` (`api`), `:vgls:android:database:real` (the Room
  entities), Room runtime, bundled SQLite, coroutines. JUnit 4 and PDFBox in tests.
- **Check:** `./gradlew :vgls:common:fixture:database:real:test`.
