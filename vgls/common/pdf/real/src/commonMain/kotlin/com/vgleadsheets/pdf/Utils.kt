package com.vgleadsheets.pdf

import net.sigmabeta.sage.pdf.PdfConfigById

fun PdfConfigById.fakeCacheKey(
    width: Int?,
    height: Int?,
    partApiId: String
): String = "fakepdf-$documentId-$partApiId-alt=$isAltSelected-$pageNumber-$width-$height-v=$cacheVersion"
