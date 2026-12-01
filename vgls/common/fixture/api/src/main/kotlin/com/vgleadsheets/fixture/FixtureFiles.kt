package com.vgleadsheets.fixture

import java.security.MessageDigest

/**
 * One file of the Fixture's pool. [logicalBytes] is what the Fixture hash covers: the PDF's bytes, or an
 * image's raw RGB pixels (the encoded JPEG is written from them, and may differ between JDKs).
 */
class FixtureFile(
    val path: String,
    val kind: Kind,
    /** PDF page count; 0 for images. */
    val pages: Int,
    /** Image size; 0 for PDFs. */
    val width: Int,
    val height: Int,
    private val content: () -> ByteArray,
) {
    enum class Kind { PDF, IMAGE }

    fun logicalBytes(): ByteArray = content()

    val digest: String by lazy {
        MessageDigest.getInstance("SHA-256").digest(content()).joinToString("") { "%02x".format(it) }
    }

    /** The same file with other content, for tests that prove the hash notices a changed file. */
    fun withContent(replacement: ByteArray) = FixtureFile(path, kind, pages, width, height) { replacement }
}

/**
 * Every sheet and image file the Fixture catalog can be asked for, and which request maps to which file.
 *
 * Files come from a bounded pool (so the app stays small) shared across songs, games and composers by a
 * fixed rule. The pool is keyed by what makes files differ to a decoder: sheets by page count, images by
 * size. Requests are keyed the way the app makes them: a sheet by song file name, part and alternate flag
 * (`pdfs/<filename>/<part>[ [ALT]].pdf` on disk), an image by its URL.
 */
class FixtureFiles private constructor(
    private val catalog: FixtureCatalog,
    val files: List<FixtureFile>,
) {
    private val songsByFilename by lazy { catalog.songs.associateBy { it.filename } }

    // A repeated image id keeps the lowest-id game.
    private val gameIdByImageId by lazy {
        buildMap { catalog.games.forEach { game -> game.igdbImageId?.let { putIfAbsent(it, game.id) } } }
    }

    /** The file for a sheet request; null where the server would answer 404 (no such song, part or page). */
    @Suppress("ReturnCount")
    fun sheet(filename: String, partApiId: String, isAlternate: Boolean): FixtureFile? {
        val song = songsByFilename[filename] ?: return null
        if (partApiId !in PARTS) return null
        // The downloader serves a song without lyrics its C sheet when Vocals is selected.
        val effectivePart = if (partApiId == VOCALS && song.lyricPageCount == 0) "C" else partApiId
        val (pages, kindIndex) = when {
            effectivePart == VOCALS -> song.lyricPageCount to 2
            isAlternate -> song.altPageCount to 1
            else -> song.pageCount to 0
        }
        if (pages == 0) return null
        return byPath[pdfPath(pages, pdfVariant(song.id, kindIndex))]
    }

    /** The file for an image URL: an IGDB cover at any size, or a composer photo. */
    @Suppress("ReturnCount")
    fun image(url: String): FixtureFile? {
        IGDB_URL.matchEntire(url)?.let { match ->
            val gameId = gameIdByImageId[match.groupValues[1]] ?: return null
            return byPath[coverPath(gameId)]
        }
        COMPOSER_URL.matchEntire(url)?.let { match ->
            val id = match.groupValues[1].toLongOrNull() ?: return null
            if (catalog.composers.none { it.id == id && it.metadataPhotoUrl == url }) return null
            return byPath[composerPhotoPath(id)]
        }
        return null
    }

    private val byPath: Map<String, FixtureFile> = files.associateBy { it.path }

    /** The same pool with one file's content swapped, for tests. */
    fun replacing(path: String, replacement: ByteArray) = FixtureFiles(
        catalog,
        files.map { if (it.path == path) it.withContent(replacement) else it },
    )

    /**
     * Canonical text of the mapping and the content digests, for the Fixture hash: one line per file
     * and per request, so a changed file, a changed rule or a different pool all change the hash.
     */
    fun canonicalLines(): List<List<Any?>> = buildList {
        files.forEach { add(listOf("file", it.path, it.digest)) }
        catalog.songs.forEach { song ->
            for (part in PARTS) {
                for (alt in listOf(false, true)) {
                    add(listOf("sheet", song.filename, part, alt, sheet(song.filename, part, alt)?.path))
                }
            }
        }
        catalog.games.forEach { add(listOf("cover", it.igdbImageId, it.igdbImageId?.let { _ -> coverPath(it.id) })) }
        catalog.composers.forEach {
            add(listOf("photo", it.metadataPhotoUrl, it.metadataPhotoUrl?.let { _ -> composerPhotoPath(it.id) }))
        }
    }

    /** The request-to-file index the app side reads, as JSON (paths are relative to the files directory). */
    fun indexJson(): String = buildString {
        append("{\n  \"fixtureHash\": \"${catalog.hash}\",\n")
        append("  \"sheets\": {\n")
        append(
            catalog.songs.joinToString(",\n") { song ->
                // Keys follow the request: part-independent file per kind; Vocals only exists with lyrics.
                val main = sheet(song.filename, "C", false)?.path
                val alt = sheet(song.filename, "C", true)?.path
                val lyric = if (song.lyricPageCount > 0) sheet(song.filename, VOCALS, false)?.path else null
                "    \"${song.filename}\": " +
                    "{\"main\": ${quote(main)}, \"alt\": ${quote(alt)}, \"lyric\": ${quote(lyric)}}"
            },
        )
        append("\n  },\n  \"covers\": {\n")
        append(
            catalog.games.filter { it.igdbImageId != null }.joinToString(",\n") {
                "    \"${it.igdbImageId}\": ${quote(coverPath(it.id))}"
            },
        )
        append("\n  },\n  \"composerPhotos\": {\n")
        append(
            catalog.composers.filter { it.metadataPhotoUrl != null }.joinToString(",\n") {
                "    \"${it.metadataPhotoUrl}\": ${quote(composerPhotoPath(it.id))}"
            },
        )
        append("\n  }\n}\n")
    }

    private fun quote(value: String?) = if (value == null) "null" else "\"$value\""

    @Suppress("MagicNumber")
    companion object {
        const val PDF_VARIANTS = 10
        const val COVER_POOL = 24
        const val PHOTO_POOL = 16

        /** IGDB `cover_big_2x`: what the app requests. */
        const val COVER_WIDTH = 528
        const val COVER_HEIGHT = 704
        const val PHOTO_WIDTH = 480
        const val PHOTO_HEIGHT = 640

        const val VOCALS = "Vocals"
        val PARTS = listOf("C", "Bb", "Eb", "F", "G", "Alto", "Bass", VOCALS)

        private val IGDB_URL = Regex("""https://images\.igdb\.com/igdb/image/upload/t_[^/]+/([A-Za-z0-9_-]+)\.[a-z]+""")
        private val COMPOSER_URL = Regex("""https://fixture\.invalid/composer/(\d+)\.jpg""")

        fun pdfPath(pages: Int, variant: Int) = "pdf/p$pages-v${variant.toString().padStart(2, '0')}.pdf"

        fun coverPath(gameId: Long) = "image/cover-${(gameId % COVER_POOL).toString().padStart(2, '0')}.jpg"

        fun composerPhotoPath(composerId: Long) =
            "image/composer-${(composerId % PHOTO_POOL).toString().padStart(2, '0')}.jpg"

        /** Songs spread over the variants; a song's main, alternate and lyric sheets differ. */
        fun pdfVariant(songId: Long, kindIndex: Int) = ((songId * 7 + kindIndex * 3) % PDF_VARIANTS).toInt()

        fun of(catalog: FixtureCatalog): FixtureFiles {
            val files = sortedMapOf<String, FixtureFile>()
            fun pdf(pages: Int, variant: Int) {
                val path = pdfPath(pages, variant)
                files.getOrPut(path) {
                    FixtureFile(path, FixtureFile.Kind.PDF, pages, 0, 0) {
                        FixturePdf.build(pages, catalog.seed * 100 + pages * 10 + variant)
                    }
                }
            }
            for (song in catalog.songs) {
                if (song.pageCount > 0) pdf(song.pageCount, pdfVariant(song.id, 0))
                if (song.altPageCount > 0) pdf(song.altPageCount, pdfVariant(song.id, 1))
                if (song.lyricPageCount > 0) pdf(song.lyricPageCount, pdfVariant(song.id, 2))
            }
            fun image(path: String, width: Int, height: Int, seed: Long) {
                files.getOrPut(path) {
                    FixtureFile(path, FixtureFile.Kind.IMAGE, 0, width, height) {
                        FixtureImagePixels.render(width, height, seed)
                    }
                }
            }
            for (game in catalog.games) {
                if (game.igdbImageId != null) {
                    image(coverPath(game.id), COVER_WIDTH, COVER_HEIGHT, catalog.seed * 1_000 + game.id % COVER_POOL)
                }
            }
            for (composer in catalog.composers) {
                if (composer.metadataPhotoUrl != null) {
                    image(
                        composerPhotoPath(composer.id),
                        PHOTO_WIDTH,
                        PHOTO_HEIGHT,
                        catalog.seed * 1_000 + 500 + composer.id % PHOTO_POOL,
                    )
                }
            }
            return FixtureFiles(catalog, files.values.toList())
        }
    }
}
