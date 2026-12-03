package com.vgleadsheets.ui.viewer

import com.vgleadsheets.model.Part
import com.vgleadsheets.model.Song
import net.sigmabeta.sage.appcomm.LCE
import kotlin.test.Test
import kotlin.test.assertEquals

class ViewerStateSheetTest {
    private fun song(lyricPageCount: Int) = Song(
        id = 1L,
        name = "Song",
        filename = "Game - Song",
        gameId = 2L,
        gameName = "Game",
        game = null,
        hasVocals = lyricPageCount > 0,
        pageCount = 2,
        altPageCount = 3,
        lyricPageCount = lyricPageCount,
        composers = null,
        playCount = 0,
        isFavorite = false,
        isAvailableOffline = false,
        isAltSelected = false,
        lastModifiedOnServer = 0L,
        lastDownloaded = 0L,
    )

    private fun state(song: Song, part: Part, alt: Boolean = false) = ViewerState(
        song = LCE.Content(song),
        partApiId = part.apiId,
        isAltSelected = LCE.Content(alt),
    )

    @Test
    fun vocalWithoutLyricPagesShowsPartCAndItsPageCount() {
        val sheet = state(song(lyricPageCount = 0), Part.VOCAL).sheet()!!

        assertEquals(Part.C.apiId, sheet.partApiId)
        assertEquals(2, sheet.pageCount)
    }

    @Test
    fun vocalWithLyricPagesShowsVocalAndItsPageCount() {
        val sheet = state(song(lyricPageCount = 4), Part.VOCAL).sheet()!!

        assertEquals(Part.VOCAL.apiId, sheet.partApiId)
        assertEquals(4, sheet.pageCount)
    }

    @Test
    fun aNormalPartIsUnchanged() {
        val sheet = state(song(lyricPageCount = 0), Part.B).sheet()!!

        assertEquals(Part.B.apiId, sheet.partApiId)
        assertEquals(2, sheet.pageCount)
    }

    @Test
    fun aNormalPartWithTheAlternateSelectedUsesTheAlternatePageCount() {
        assertEquals(3, state(song(lyricPageCount = 0), Part.B, alt = true).sheet()!!.pageCount)
    }

    @Test
    fun theLyricsWarningShowsOnlyWhenVocalFellBackToPartC() {
        assertEquals(true, state(song(lyricPageCount = 0), Part.VOCAL).shouldShowLyricsWarning())
        assertEquals(false, state(song(lyricPageCount = 4), Part.VOCAL).shouldShowLyricsWarning())
        assertEquals(false, state(song(lyricPageCount = 0), Part.B).shouldShowLyricsWarning())
    }
}
