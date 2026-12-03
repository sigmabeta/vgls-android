package com.vgleadsheets.images

import kotlinx.collections.immutable.ImmutableList
import net.sigmabeta.sage.images.PdfSize

/** What a branded placeholder Sheet shows while a Page loads, or in previews: which Page of which song. */
data class LoadingIndicatorConfig(
    val title: String,
    val gameName: String,
    val composers: ImmutableList<String>,
    val pageNumber: Int,
    val loaderSize: PdfSize,
    val maxWidth: Int? = null,
    val maxHeight: Int? = null,
)
