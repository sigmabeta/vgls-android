package com.vgleadsheets.pdf

import coil3.PlatformContext
import coil3.request.Options
import com.vgleadsheets.urlinfo.UrlInfo
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.pdf.PdfImageKeyer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class PartCacheKeyHookTest {
    private val options = Options(PlatformContext.INSTANCE)

    private val config = PdfConfigById(
        documentId = 9L,
        pageNumber = 0,
        isAltSelected = false,
        pdfSize = PdfSize.THUMBNAIL,
        maxWidth = 100,
        maxHeight = 100,
    )

    @Test
    fun twoPartsOfTheSameSongGetDifferentImageKeys() {
        val partC = PdfImageKeyer(PartCacheKeyHook { UrlInfo(partId = "C") }).key(config, options)
        val partBb = PdfImageKeyer(PartCacheKeyHook { UrlInfo(partId = "Bb") }).key(config, options)

        assertNotEquals(partC, partBb)
    }

    @Test
    fun theKeyCarriesTheSelectedPart() {
        val key = PdfImageKeyer(PartCacheKeyHook { UrlInfo(partId = "Eb") }).key(config, options)

        assertEquals("pdf-9-Eb-alt=false-0-100-100-v=0", key)
    }

    @Test
    fun keyingWithNoPartSelectedFails() {
        val keyer = PdfImageKeyer(PartCacheKeyHook { UrlInfo() })

        assertFailsWith<IllegalStateException> { keyer.key(config, options) }
    }
}
