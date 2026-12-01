package com.vgleadsheets.fixture

/**
 * Answers "which bundled file serves this request?" from the generated `index.json`, so the benchmark app
 * needs no catalog. It mirrors [FixtureFiles.sheet] and [FixtureFiles.image] (a host test compares the two
 * over every request the catalog can produce). Results are paths relative to the files directory.
 *
 * Anything the index doesn't list is null: the caller must fail loudly rather than fall back to the network.
 */
class FixtureRequestResolver private constructor(
    private val sheets: Map<String, SheetPaths>,
    private val covers: Map<String, String>,
    private val composerPhotos: Map<String, String>,
) {
    private class SheetPaths(val main: String?, val alt: String?, val lyric: String?)

    /**
     * The sheet for a download of `<partApiId>/<fileName>`, where [fileName] is the decoded last path
     * segment: the song's file name, an optional ` [ALT]`, and `.pdf`.
     */
    fun sheet(partApiId: String, fileName: String): String? {
        val stem = fileName.removeSuffix(PDF_SUFFIX)
        val isAlternate = stem.endsWith(ALT_SUFFIX)
        val paths = sheets[stem.removeSuffix(ALT_SUFFIX)]
        val valid = partApiId in FixtureFiles.PARTS && fileName.endsWith(PDF_SUFFIX)
        return when {
            paths == null || !valid -> null

            // Alternate Vocals resolves like Vocals: the page count follows the lyric sheet.
            partApiId == FixtureFiles.VOCALS -> paths.lyric

            isAlternate -> paths.alt

            else -> paths.main
        }
    }

    /** The file for an image URL (an IGDB cover at any size, or a composer photo). */
    fun image(url: String): String? {
        IGDB_URL.matchEntire(url)?.let { return covers[it.groupValues[1]] }
        return composerPhotos[url]
    }

    companion object {
        private const val PDF_SUFFIX = ".pdf"
        private const val ALT_SUFFIX = " [ALT]"

        private val IGDB_URL = Regex("""https://images\.igdb\.com/igdb/image/upload/t_[^/]+/([A-Za-z0-9_-]+)\.[a-z]+""")

        private val SHEET_ENTRY = Regex(
            """"([^"]+)":\s*\{"main":\s*(null|"[^"]*"),\s*"alt":\s*(null|"[^"]*"),\s*"lyric":\s*(null|"[^"]*")\}""",
        )
        private val PAIR_ENTRY = Regex(""""([^"]+)":\s*"([^"]+)"""")

        /** Reads the `index.json` the generator writes; the format is ours, so a scan is enough. */
        fun parse(indexJson: String): FixtureRequestResolver {
            val sheets = section(indexJson, "sheets", "covers")
            val covers = section(indexJson, "covers", "composerPhotos")
            val photos = indexJson.substringAfter("\"composerPhotos\"", missingDelimiterValue = "")
            return FixtureRequestResolver(
                sheets = SHEET_ENTRY.findAll(sheets).associate { match ->
                    val (name, main, alt, lyric) = match.destructured
                    name to SheetPaths(unquote(main), unquote(alt), unquote(lyric))
                },
                covers = PAIR_ENTRY.findAll(covers).associate { it.groupValues[1] to it.groupValues[2] },
                composerPhotos = PAIR_ENTRY.findAll(photos).associate { it.groupValues[1] to it.groupValues[2] },
            )
        }

        private fun section(text: String, name: String, next: String): String =
            text.substringAfter("\"$name\"", "").substringBefore("\"$next\"")

        private fun unquote(value: String) = if (value == "null") null else value.removeSurrounding("\"")
    }
}
