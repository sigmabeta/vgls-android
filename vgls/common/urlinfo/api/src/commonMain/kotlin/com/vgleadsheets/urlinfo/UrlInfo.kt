package com.vgleadsheets.urlinfo

data class UrlInfo(
    val loaded: Boolean = false,
    val baseBaseUrl: String? = null,
    val apiBaseUrl: String? = null,
    val imageBaseUrl: String? = null,
    val pdfBaseUrl: String? = null,
    val partId: String? = null,
)

/** The selected part's api id; throws [IllegalStateException] until a part has been chosen. */
fun UrlInfo.requirePartId(): String = partId ?: throw IllegalStateException("No part selected.")
