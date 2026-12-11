package com.vgleadsheets.ui.viewer

import com.vgleadsheets.downloader.sheetPartApiId
import com.vgleadsheets.model.Song
import com.vgleadsheets.strings.VglsStringId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageState
import net.sigmabeta.sage.components.ErrorStateListModel
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.ui.StringProvider

data class ViewerState(
    val song: LCE<Song> = LCE.Uninitialized,
    val partApiId: String? = null,
    /** The 0-based Focused page: the requested Page on opening, then wherever the page strip moves it. */
    val focusedPage: Int = 0,
    val buttonsVisible: Boolean = true,
    val keepScreenOn: Boolean? = null,
    /** When true, the page strip scrolls freely in portrait instead of snapping one page per swipe. */
    val scrollFreelyInPortrait: Boolean = false,
    val isZoomedIn: Boolean = false,
    val isAltSelected: LCE<Boolean> = LCE.Uninitialized,
    val isSongHistoryEntryRecorded: Boolean = false,
) : SageState {
    fun title(stringProvider: StringProvider): TitleBarModel = if (song is LCE.Content) {
            val gameName = song.data.gameName
            TitleBarModel(
                title = song.data.name,
                subtitle = stringProvider.getStringOneArg(VglsStringId.SCREEN_SUBTITLE_SONG_DETAIL, gameName),
            )
        } else {
            TitleBarModel()
        }

    /**
     * The whole Sheet the viewer shows, for the selected part (Part C for a vocal part with no lyric
     * Pages, as the downloaders pick it), or null until the song, the part and the alternate
     * selection have loaded or when it has no Pages.
     */
    fun sheet(): ViewerSheet? {
        if (song !is LCE.Content || partApiId == null || isAltSelected !is LCE.Content) return null
        val actualPartApiId = song.data.sheetPartApiId(partApiId)
        val pageCount = song.data.pageCount(actualPartApiId, isAltSelected.data)
        return pageCount.takeIf { it > 0 }?.let { count ->
            ViewerSheet(
                config = PdfConfigById(
                    documentId = song.data.id,
                    pageNumber = null,
                    isAltSelected = isAltSelected.data,
                    pdfSize = PdfSize.FILL,
                    cacheVersion = song.data.lastModifiedOnServer,
                ),
                partApiId = actualPartApiId,
                title = song.data.name,
                gameName = song.data.gameName,
                composers = song.data.composers?.map { it.name }?.toImmutableList() ?: persistentListOf(),
                pageCount = count,
            )
        }
    }

    fun error(stringProvider: StringProvider): ImmutableList<ErrorStateListModel> = if (song is LCE.Error) {
        persistentListOf(
            ErrorStateListModel(
                failedOperationName = song.operationName,
                errorString = stringProvider.getString(VglsStringId.ERROR_VIEWER_SONG_NOT_FOUND),
                error = song.error
            )
        )
    } else {
        persistentListOf()
    }

    fun shouldShowLyricsWarning(): Boolean = if (song is LCE.Content && partApiId != null) {
            song.data.sheetPartApiId(partApiId) != partApiId
        } else {
            false
        }
}

/**
 * One Sheet as the viewer shows it: [config] addresses the whole document (no page number), and
 * [partApiId] is the part it is drawn for, so a change of part opens it again.
 */
data class ViewerSheet(
    val config: PdfConfigById,
    val partApiId: String,
    val title: String,
    val gameName: String,
    val composers: ImmutableList<String>,
    val pageCount: Int,
) {
    /**
     * What a screen reader announces for the 0-based [page], and what the benchmark looks for: in
     * English, "<title> from <game>, page <page + 1>".
     */
    fun pageDescription(page: Int, stringProvider: StringProvider): String = stringProvider.getStringTwoArgs(
        VglsStringId.ACCY_CDESC_VIEWER_PAGE,
        stringProvider.getStringTwoArgs(VglsStringId.ACCY_CDESC_VIEWER_SHEET, title, gameName),
        (page + 1).toString(),
    )
}
