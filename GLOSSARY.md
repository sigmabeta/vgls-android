# VGLeadSheets

The mobile and desktop companion to vgleadsheets.com: browsing and viewing video-game lead sheets.

## Language

### Performance measurement

**Axis**:
One dimension of performance that is measured and judged on its own. VGLeadSheets has two: `ui` and
`startup`.
_Avoid_: Suite, test, metric

**Scenario**:
One named, reproducible workload within an **Axis**, measured the same way every time.
_Avoid_: Test case, benchmark

**Baseline**:
One device's recorded results for an **Axis**, which later results from the same kind of device are
judged against.
_Avoid_: Golden, reference, target

**Fixture**:
The fixed content every **Scenario** runs on: a generated catalog about as large as the real one, a
returning user's play history and favorites, and sheet and image files made for the purpose. It
contains no real catalog data, and results from different Fixtures are never compared.
_Avoid_: Mock data, fake data, corpus, snapshot

**Time to first content**:
The time from launch until Home shows its first image-bearing row, whether or not the image itself
has loaded.
_Avoid_: Startup time, load time

### Navigation

**Deep link**:
An address that opens one of the app's screens directly, with Home beneath it when the app was not
already running.
_Avoid_: App link, URL, shortcut
