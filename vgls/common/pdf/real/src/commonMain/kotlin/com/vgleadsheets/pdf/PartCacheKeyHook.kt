package com.vgleadsheets.pdf

import com.vgleadsheets.urlinfo.UrlInfo
import com.vgleadsheets.urlinfo.UrlInfoProvider
import com.vgleadsheets.urlinfo.requirePartId
import net.sigmabeta.sage.pdf.PdfCacheKeyHook
import net.sigmabeta.sage.pdf.PdfConfigById

/**
 * Folds the selected part into SAGE's image cache key, so each part of a song gets its own cached
 * images. Keying before a part has been chosen in [urlInfo] fails.
 */
class PartCacheKeyHook(
    private val urlInfo: () -> UrlInfo,
) : PdfCacheKeyHook {
    constructor(urlInfoProvider: UrlInfoProvider) : this({ urlInfoProvider.urlInfoFlow.value })

    override fun extraKey(config: PdfConfigById): String = urlInfo().requirePartId()
}
