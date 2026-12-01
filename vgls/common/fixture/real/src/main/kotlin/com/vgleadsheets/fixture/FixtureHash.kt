package com.vgleadsheets.fixture

import java.security.MessageDigest

/**
 * SHA-256 over a canonical text form of the catalog: one line per row, fields in a fixed order and
 * escaped, so it depends on the content and never on column order, schema or database bytes.
 */
object FixtureHash {
    fun of(catalog: FixtureCatalog, files: FixtureFiles = catalog.files): String {
        val text = canonicalText(catalog, files)
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    fun canonicalText(catalog: FixtureCatalog, files: FixtureFiles = catalog.files): String = buildString {
        line("fixture", catalog.seed, catalog.clockMs)
        catalog.games.forEach { line("game", it.id, it.name, it.igdbImageId, it.hasVocalSongs, it.aliases) }
        catalog.composers.forEach {
            line("composer", it.id, it.name, it.metadataPhotoUrl, it.hasVocalSongs, it.aliases)
        }
        catalog.tagKeys.forEach { line("tagKey", it.id, it.name) }
        catalog.tagValues.forEach { line("tagValue", it.id, it.tagKeyId, it.name) }
        catalog.songs.forEach {
            line(
                "song", it.id, it.name, it.filename, it.gameId, it.composerIds, it.tagValueIds,
                it.pageCount, it.altPageCount, it.lyricPageCount, it.hasVocals, it.lastModifiedMs, it.aliases,
            )
        }
        catalog.plays.forEach { line("play", it.songId, it.timeMs) }
        catalog.searches.forEach { line("search", it.query, it.timeMs) }
        line("favoriteSongs", catalog.favoriteSongIds)
        line("favoriteGames", catalog.favoriteGameIds)
        line("favoriteComposers", catalog.favoriteComposerIds)
        files.canonicalLines().forEach { fields -> line(fields) }
    }

    private fun StringBuilder.line(vararg fields: Any?) = line(fields.toList())

    private fun StringBuilder.line(fields: List<Any?>) {
        fields.joinTo(this, separator = "|") { field -> escape(render(field)) }
        append('\n')
    }

    private fun render(field: Any?): String = when (field) {
        null -> "~"
        is List<*> -> field.joinToString(",") { escape(render(it)) }
        else -> field.toString()
    }

    private fun escape(text: String) = text
        .replace("\\", "\\\\")
        .replace("|", "\\p")
        .replace(",", "\\c")
        .replace("\n", "\\n")
}
