package com.vgleadsheets.ui.viewer

import com.vgleadsheets.strings.loadVglsStrings
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.ui.MapStringProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class ViewerSheetTest {
    private val sheet = ViewerSheet(
        config = PdfConfigById(documentId = 1, pageNumber = null, isAltSelected = false, pdfSize = PdfSize.FILL),
        partApiId = "C",
        title = "Battle Theme",
        gameName = "Some Quest",
        composers = persistentListOf(),
        pageCount = 3,
    )

    @Test
    fun aPageIsDescribedByTitleGameAndOneBasedNumber() = runTest {
        val strings = MapStringProvider(loadVglsStrings())

        // The benchmark finds Pages by this text, so it must not change.
        assertEquals("Battle Theme from Some Quest, page 2", sheet.pageDescription(1, strings))
    }
}
