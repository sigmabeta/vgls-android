package com.vgleadsheets.downloader

import com.vgleadsheets.model.Part
import com.vgleadsheets.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals

class SheetPartTest {
    private fun song(lyricPageCount: Int) = Song(
        id = 1L,
        name = "Song",
        filename = "Game - Song",
        gameId = 2L,
        gameName = "Game",
        game = null,
        hasVocals = lyricPageCount > 0,
        pageCount = 2,
        altPageCount = 0,
        lyricPageCount = lyricPageCount,
        composers = null,
        playCount = 0,
        isFavorite = false,
        isAvailableOffline = false,
        isAltSelected = false,
        lastModifiedOnServer = 0L,
        lastDownloaded = 0L,
    )

    @Test
    fun vocalPartFallsBackToPartCWhenTheSongHasNoLyrics() {
        assertEquals(Part.C.apiId, song(lyricPageCount = 0).sheetPartApiId(Part.VOCAL.apiId))
    }

    @Test
    fun vocalPartIsKeptWhenTheSongHasLyrics() {
        assertEquals(Part.VOCAL.apiId, song(lyricPageCount = 1).sheetPartApiId(Part.VOCAL.apiId))
    }

    @Test
    fun otherPartsAreNeverReplaced() {
        assertEquals(Part.C.apiId, song(lyricPageCount = 0).sheetPartApiId(Part.C.apiId))
        assertEquals(Part.B.apiId, song(lyricPageCount = 0).sheetPartApiId(Part.B.apiId))
    }
}
