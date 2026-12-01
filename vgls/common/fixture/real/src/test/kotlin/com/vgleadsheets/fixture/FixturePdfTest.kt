package com.vgleadsheets.fixture

import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.PDFRenderer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FixturePdfTest {
    @Test
    fun theSameArgumentsGiveTheSameBytes() {
        assertArrayEquals(FixturePdf.build(3, 42), FixturePdf.build(3, 42))
        assertFalse(FixturePdf.build(3, 42).contentEquals(FixturePdf.build(3, 43)))
    }

    @Test
    fun anIndependentReaderSeesTheRequestedPagesAtLetterSize() {
        for (pages in 1..6) {
            Loader.loadPDF(FixturePdf.build(pages, 7L)).use { document ->
                assertEquals(pages, document.numberOfPages)
                val box = document.getPage(0).mediaBox
                assertEquals(612f, box.width, 0f)
                assertEquals(792f, box.height, 0f)
            }
        }
    }

    @Test
    fun everyPageRendersWithStaffLinesAndNotes() {
        Loader.loadPDF(FixturePdf.build(2, 9L)).use { document ->
            val renderer = PDFRenderer(document)
            repeat(document.numberOfPages) { page ->
                val image = renderer.renderImageWithDPI(page, 72f)
                var dark = 0
                for (y in 0 until image.height) {
                    for (x in 0 until image.width) {
                    if ((image.getRGB(x, y) and 0xFF) < 128) dark++
                }
                }
                val fraction = dark.toDouble() / (image.width * image.height)
                assertTrue("page $page ink $fraction", fraction in 0.01..0.5)
            }
        }
    }

    @Test
    fun theCrossReferenceTablePointsAtEveryObject() {
        val text = String(FixturePdf.build(3, 1L), Charsets.ISO_8859_1)
        val startXref = text.substringAfterLast("startxref\n").substringBefore("\n").toInt()
        assertTrue(text.startsWith("xref\n", startXref))
        val entries = text.substring(startXref).lines().drop(2).takeWhile { it.endsWith(" n ") || it.endsWith(" f ") }
        assertEquals(1 + 2 + 3 * 2, entries.size)
        entries.drop(1).forEachIndexed { index, entry ->
            assertEquals(20, entry.length + 1)
            assertTrue(text.startsWith("${index + 1} 0 obj\n", entry.substring(0, 10).toInt()))
        }
        assertTrue(text.endsWith("%%EOF\n"))
    }

    @Test
    fun morePagesMeansMoreBytes() {
        assertNotEquals(FixturePdf.build(1, 5).size, FixturePdf.build(2, 5).size)
        assertTrue(FixturePdf.build(1, 5).size > 20_000)
    }
}
