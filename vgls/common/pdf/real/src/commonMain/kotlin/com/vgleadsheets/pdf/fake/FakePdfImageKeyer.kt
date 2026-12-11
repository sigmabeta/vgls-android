package com.vgleadsheets.pdf.fake

import coil3.key.Keyer
import coil3.request.Options
import com.vgleadsheets.urlinfo.requirePartId
import net.sigmabeta.sage.pdf.PdfConfigById
import com.vgleadsheets.pdf.fakeCacheKey
import com.vgleadsheets.urlinfo.UrlInfoProvider

class FakePdfImageKeyer(
    private val urlInfoProvider: UrlInfoProvider,
) : Keyer<PdfConfigById> {
    override fun key(data: PdfConfigById, options: Options): String {
        val cacheKey = data.fakeCacheKey(
            data.maxWidth,
            data.maxHeight,
            urlInfoProvider.urlInfoFlow.value.requirePartId(),
        )
        return cacheKey
    }
}
