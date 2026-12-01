package com.vgleadsheets.fixture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FixtureRequestResolverTest {
    private val catalog = FixtureGenerator.generate()
    private val files = catalog.files
    private val resolver = FixtureRequestResolver.parse(files.indexJson())

    @Test
    fun everySheetRequestTheAppCanMakeResolvesLikeTheFixtureFiles() {
        val requests = catalog.songs.flatMap { song ->
            FixtureFiles.PARTS.flatMap { part -> listOf(false, true).map { alt -> Triple(song, part, alt) } }
                // The app asks for Vocals only when the song has lyrics; otherwise it asks for C.
                .filterNot { (_, part, _) -> part == FixtureFiles.VOCALS && song.lyricPageCount == 0 }
        }
        var resolved = 0
        for ((song, part, alt) in requests) {
            val name = song.filename + (if (alt) " [ALT]" else "") + ".pdf"
            val expected = files.sheet(song.filename, part, alt && part != FixtureFiles.VOCALS)?.path
            assertEquals("${song.filename} $part alt=$alt", expected, resolver.sheet(part, name))
            if (expected != null) resolved++
        }
        assertTrue("some requests resolve", resolved > catalog.songs.size)
    }

    @Test
    fun everyImageUrlTheCatalogCanProduceResolvesToTheFixtureFile() {
        val covers = catalog.games.mapNotNull { it.igdbImageId }
        assertTrue(covers.isNotEmpty())
        for (game in catalog.games.filter { it.igdbImageId != null }) {
            for (size in listOf("t_cover_big_2x", "t_thumb", "t_cover_big")) {
                val url = "https://images.igdb.com/igdb/image/upload/$size/${game.igdbImageId}.jpg"
                assertEquals(url, files.image(url)?.path, resolver.image(url))
                assertNotNull(url, resolver.image(url))
            }
        }
        val photos = catalog.composers.mapNotNull { it.metadataPhotoUrl }
        assertTrue(photos.isNotEmpty())
        for (url in photos) {
            assertEquals(url, files.image(url)?.path, resolver.image(url))
            assertNotNull(url, resolver.image(url))
        }
    }

    @Test
    fun everyResolvedPathIsAFileOfThePool() {
        val pool = files.files.map { it.path }.toSet()
        val song = catalog.songs.first()
        assertTrue(resolver.sheet("C", song.filename + ".pdf") in pool)
        assertTrue(resolver.image(catalog.composers.first { it.metadataPhotoUrl != null }.metadataPhotoUrl!!) in pool)
    }

    @Test
    fun unknownRequestsResolveToNothing() {
        val song = catalog.songs.first { it.altPageCount == 0 }
        assertNull(resolver.sheet("C", "No Such Song.pdf"))
        assertNull(resolver.sheet("Tuba", song.filename + ".pdf"))
        assertNull(resolver.sheet("C", song.filename + " [ALT].pdf"))
        assertNull(resolver.sheet("C", song.filename))
        assertNull(resolver.image("https://images.igdb.com/igdb/image/upload/t_cover_big_2x/nope.jpg"))
        assertNull(resolver.image("https://fixture.invalid/composer/999999.jpg"))
        assertNull(resolver.image("https://example.com/cover.jpg"))
    }
}
