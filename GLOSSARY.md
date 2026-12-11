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

**Fixture**:
The fixed content every **Scenario** runs on: a generated catalog about as large as the real one, a
returning user's play history and favorites, and sheet and image files made for the purpose. It
contains no real catalog data, and results from different Fixtures are never compared.
_Avoid_: Mock data, fake data, corpus, snapshot

**Time to first content**:
The time from launch until Home shows its first image-bearing row, whether or not the image itself
has loaded.
_Avoid_: Startup time, load time

### Viewing

**Sheet**:
The lead sheet for one song in one part, made of one or more **Pages** read left to right.
_Avoid_: Document, PDF, score

**Page**:
One page of a **Sheet**, always shown whole at the default zoom.
_Avoid_: Slide, frame, item

**Turn**:
One step forward or back through a **Sheet** that ends with the next or previous **Page** fully
visible. Unlike a scroll, a Turn never stops partway between Pages.
_Avoid_: Page flip, skip, jump, scroll

**Focused page**:
The **Page** the reader is on: the one that most recently became fully visible, whether by a
**Turn**, a scroll, or opening the **Sheet**. While zoomed in, it is the Page under the centre of
the view. Rotating or resizing keeps it fully visible.
_Avoid_: Current page, active page, selected page, leftmost page

### Navigation

**Deep link**:
An address that opens one of the app's screens directly, with Home beneath it when the app was not
already running.
_Avoid_: App link, URL, shortcut
