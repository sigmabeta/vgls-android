# `:vgls:common:trace:api`

> The names of VGLS's own trace sections, defined once for the app code that opens them and the benchmark that sums them.

`TraceSections` holds string constants (a `TraceSectionMetric` matches exact names). The pdf renderer and the sheet
composables open sections with them; `:benchmark` lists them in each Scenario's `traceSections`.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** none.
