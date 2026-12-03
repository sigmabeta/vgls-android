# View Sheets as one zoomable strip in SAGE

The viewer used a pager when the window was narrower than a page and free horizontal scrolling when
it was wider. Its arrow turns panned by a computed width and could stop between Pages, which is
wrong for reading music mid-performance. It is replaced by one horizontal strip of Pages in every
window shape. Scrolling is free and may rest anywhere, but a **Turn** always ends with a whole
**Page** in view and moves the **Focused page**. In a narrow window a Turn moves one Page. In a wide
window it centres the target Page, or, when an even number of Pages fit, centres the edge between
the target and the Page it came from. The whole strip zooms as one surface. While zoomed, the
on-screen buttons hide and a hardware turn only resets the zoom. Where a Turn lands is computed by
a pure, unit-tested function, because we expect to tune it repeatedly.

The strip and all PDF decoding live in SAGE, not VGLeadSheets, because other apps need PDF display.
Apps supply a `PdfFileSource` (config to local file) and a cache-key hook, and keep downloading,
part selection and branding. SAGE owns a `DocumentRegionDecoder` interface that decodes any region
of the whole strip at a power-of-two sample size, implemented over `PdfRenderer` on Android and PDFBox
on desktop. The strip draws its own tiles inside telephoto's `Modifier.zoomable`, the same on both
platforms: a low-resolution layer of every Page, with sharp tiles for the visible part at the zoom's
sample size, so zoom stays sharp. The Page aspect ratio comes from the decoder (the first Page), not
from the app.

**Revised** after a spike: the decision first drew the strip as one sub-sampled image (telephoto's
`SubSamplingImage` over a PDF region decoder). Telephoto's sub-sampling-image has no desktop API, so
it could not serve both platforms, and SAGE took the tiling over itself.

## Considered Options

- **A row of separate page images inside one `Modifier.zoomable`.** Uses only public APIs and makes
  page geometry trivial, but zoom stays blurry until each Page re-renders, and Android would lose
  its tiled decoder.
- **Telephoto's `SubSamplingImage` over a PDF region decoder.** The first decision. Rejected by the
  spike: it has no desktop API, and its region decoder interface is internal to telephoto.
- **Always turning by a whole screenful.** Rejected: in a wide window, the reader wants the next
  Page brought into view, not the whole view replaced.

## Consequences

- SAGE maintains its own tiling (sample sizes, the tile grid, a tile cache) instead of telephoto's.
  Telephoto (zoomable only) is a dependency of the page-strip module only, and nothing depends on its
  internals.
- Every Page is assumed to have the same aspect ratio, which the decoder reads from the first Page.
- `PdfConfigById.songId` becomes `documentId`.
