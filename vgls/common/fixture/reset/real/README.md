# `:vgls:common:fixture:reset:real`

> Puts a live user-content database back to the Fixture's rows without closing it.

`UserContentResetter` is the SQL only. The benchmark variant calls it between iterations so each measured
iteration starts from the same plays, favourites and searches; it reports which tables had drifted.

## Module facts

- **Plugin:** `sage.jvm`; **Target:** JVM; **Source set:** `src/main/kotlin`.
- **Dependencies:** Room runtime (`api`), coroutines. Tests also use `:vgls:common:fixture:api`, `:real`,
  `:database:real` and `:vgls:android:database:real`.
