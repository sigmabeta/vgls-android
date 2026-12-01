# Benchmark a generated Fixture with real decoders

Performance benchmarks run on a generated Fixture rather than the live catalog, so results don't move
when the site does and no catalog data is committed. Sheets and images still go through the real PDF
renderer and image decoders, reading local files, because that work is a large part of what users
wait for and the existing fake mode skips it. The benchmark build inherits R8 from release and has its
own application ID, so it measures shipping code without touching an installed app's data.

## Considered Options

- **Frozen copy of the real digest:** real text and relationships, but commits catalog data.
- **Live API, or real images pre-warmed over the network:** results depend on the site and network.
- **Existing fake mode:** fewer than 20 games and 100 songs, and draws bitmaps without rendering PDFs.
- **Importing the Fixture through the first-run update:** replaced by databases generated at build
  time from the Room schema, so seeding is fast and a schema change regenerates them.

## Consequences

- Home's modules take an injected clock and Random, so a fixed Fixture yields a fixed Home.
- Results carry a hash of the Fixture's logical content; results with different hashes are not compared.
