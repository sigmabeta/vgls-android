package com.vgleadsheets.downloader

import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.pdf.PdfFile
import net.sigmabeta.sage.pdf.PdfFileSource

/**
 * Downloads and caches sheet PDFs. As a [PdfFileSource] it is what SAGE's image fetcher reads pages
 * from; [getSheet] picks the part (and its Part C fallback) and fetches the file.
 */
interface SheetDownloader : PdfFileSource {
    suspend fun getSheet(config: PdfConfigById): SheetFileResult

    override suspend fun getPdf(config: PdfConfigById): PdfFile {
        val sheet = getSheet(config)
        return PdfFile(sheet.path, fromNetwork = sheet.sourceType == SheetSourceType.NETWORK)
    }

    suspend fun downloadFile(
        fileName: String,
        partApiId: String,
        isAlternate: Boolean,
    )

    suspend fun doesFileExist(
        fileName: String,
        partApiId: String,
        isAlternate: Boolean,
    ): Boolean

    suspend fun clearFilesForSong(fileName: String)
}
