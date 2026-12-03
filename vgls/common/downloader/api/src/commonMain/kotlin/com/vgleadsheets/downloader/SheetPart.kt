package com.vgleadsheets.downloader

import com.vgleadsheets.model.Part
import com.vgleadsheets.model.Song

/**
 * The part whose PDF actually backs [selectedPartApiId] for this song: a song with no lyrics has no
 * vocal sheet, so it shows Part C instead.
 */
fun Song.sheetPartApiId(selectedPartApiId: String): String =
    if (selectedPartApiId == Part.VOCAL.apiId && lyricPageCount == 0) Part.C.apiId else selectedPartApiId
