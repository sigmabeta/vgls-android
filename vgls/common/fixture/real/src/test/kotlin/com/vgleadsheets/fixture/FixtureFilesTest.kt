package com.vgleadsheets.fixture

import org.apache.pdfbox.Loader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FixtureFilesTest {
    private val catalog = FixtureGenerator.generate()
    private val files = catalog.files

    @Test
    fun everySheetTheCatalogStatesResolvesToAPdfWithThatManyPages() {
        for (song in catalog.songs) {
            val expected = listOf(
                Triple("C", false, song.pageCount),
                Triple("Bb", false, song.pageCount),
                Triple("Alto", true, song.altPageCount),
                Triple("Vocals", false, if (song.lyricPageCount > 0) song.lyricPageCount else song.pageCount),
            )
            for ((part, alt, pages) in expected) {
                val file = files.sheet(song.filename, part, alt)
                if (pages == 0) {
                    assertNull("${song.filename} $part alt=$alt", file)
                } else {
                    assertNotNull("${song.filename} $part alt=$alt", file)
                    assertEquals(pages, file!!.pages)
                }
            }
        }
    }

    @Test
    fun sampledPoolPdfsOpenWithTheRightPageCount() {
        files.files.filter { it.kind == FixtureFile.Kind.PDF }.forEach { file ->
            Loader.loadPDF(file.logicalBytes()).use { assertEquals(file.path, file.pages, it.numberOfPages) }
        }
    }

    @Test
    fun aSongsDifferentSheetKindsAreDifferentFilesButPartsShareOne() {
        val song = catalog.songs.first { it.altPageCount > 0 && it.lyricPageCount > 0 }
        assertSame(files.sheet(song.filename, "C", false), files.sheet(song.filename, "Eb", false))
        assertTrue(files.sheet(song.filename, "C", false)!!.path != files.sheet(song.filename, "C", true)!!.path)
    }

    @Test
    fun unknownRequestsResolveToNothing() {
        assertNull(files.sheet("Nope", "C", false))
        assertNull(files.sheet(catalog.songs.first().filename, "Tuba", false))
        assertNull(files.image("https://example.com/x.jpg"))
        assertNull(files.image("https://images.igdb.com/igdb/image/upload/t_cover_big_2x/unknown.jpg"))
    }

    @Test
    fun everyCoverAndPhotoUrlResolvesToAnImageOfTheRightSize() {
        val covered = catalog.games.filter { it.igdbImageId != null }
        assertTrue(covered.isNotEmpty())
        for (game in covered) {
            for (size in listOf("t_cover_big_2x", "t_cover_small_2x")) {
                val file = files.image("https://images.igdb.com/igdb/image/upload/$size/${game.igdbImageId}.jpg")
                assertEquals(FixtureFiles.COVER_WIDTH, file!!.width)
                assertEquals(FixtureFiles.COVER_HEIGHT, file.height)
            }
        }
        val photos = catalog.composers.mapNotNull { it.metadataPhotoUrl }
        assertTrue(photos.isNotEmpty())
        photos.forEach { assertEquals(FixtureFiles.PHOTO_WIDTH, files.image(it)!!.width) }
    }

    @Test
    fun theImagePixelsAreDeterministicAndTheSizeIsRight() {
        val image = files.files.first { it.kind == FixtureFile.Kind.IMAGE }
        assertEquals(image.width * image.height * 3, image.logicalBytes().size)
        assertTrue(image.logicalBytes().contentEquals(image.logicalBytes()))
    }

    @Test
    fun theFilesAreABoundedPoolWithMoreDistinctFilesThanAListScreenShows() {
        val pdfs = files.files.count { it.kind == FixtureFile.Kind.PDF }
        val images = files.files.count { it.kind == FixtureFile.Kind.IMAGE }
        assertTrue("pdfs $pdfs", pdfs in 30..FixtureConstants.MAX_PAGE_COUNT * FixtureFiles.PDF_VARIANTS)
        assertTrue("images $images", images in 20..FixtureFiles.COVER_POOL + FixtureFiles.PHOTO_POOL)
        val total = files.files.sumOf { it.logicalBytes().size.toLong() }
        assertTrue("raw bytes $total", total > 0)
    }

    @Test
    fun changingOneFileChangesTheHash() {
        val baseline = FixtureHash.of(catalog)
        assertEquals(baseline, FixtureHash.of(catalog, files))
        for (file in listOf(files.files.first { it.kind == FixtureFile.Kind.PDF }, files.files.last())) {
            val changed = files.replacing(file.path, file.logicalBytes().copyOf().also { it[it.size / 2]++ })
            assertNotEquals(file.path, baseline, FixtureHash.of(catalog, changed))
        }
    }

    @Test
    fun theHashStillMovesWithTheRestOfTheCatalog() {
        assertNotEquals(catalog.hash, FixtureGenerator.generate(seed = 3).hash)
    }

    @Test
    fun theIndexListsEveryRequest() {
        val index = files.indexJson()
        assertTrue(index.contains(catalog.hash))
        assertTrue(catalog.songs.all { index.contains("\"${it.filename}\"") })
    }
}
