# `:vgls:common:fixture:fake`

> The benchmark build's API stand-in: nothing is newer than the Fixture, and no digest or sheet is served over the network.

`FixtureVglsApi` replaces the real VGLS API in the benchmark variant only. The app's debug and release builds
do not depend on this module.

## Module facts

- **Plugin:** `sage.jvm`; **Target:** JVM; **Source set:** `src/main/kotlin`.
- **Dependencies:** `:vgls:common:fixture:api` and `:vgls:common:network:api` (`api`), Ktor client core.
- **Used by:** `:apps:android`'s benchmark variant.
