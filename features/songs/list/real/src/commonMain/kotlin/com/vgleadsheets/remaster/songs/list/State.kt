package com.vgleadsheets.remaster.songs.list

import com.vgleadsheets.model.Song
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.ImageNameCaptionListModel
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.list.PagedWindow
import net.sigmabeta.sage.list.PaginationType
import net.sigmabeta.sage.list.toListItems
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

data class State(
    val window: PagedWindow<Song> = PagedWindow(),
) : ListState() {
    override val paginationType = PaginationType.Standard()

    override fun title(stringProvider: StringProvider) = TitleBarModel(
        title = stringProvider.getString(VglsStringId.SCREEN_TITLE_BROWSE_ALL)
    )

    override fun toListItems(stringProvider: StringProvider): List<ListModel> =
        when (val loaded = window.content) {
            is LCE.Error -> error(LOAD_OPERATION_NAME, loaded.error)

            is LCE.Loading -> loading(
                operationName = loaded.operationName,
                loadingType = LoadingType.TEXT_CAPTION_IMAGE,
                loadingItemCount = LOADING_ITEM_COUNT,
                loadingWithHeader = false,
            )

            LCE.Uninitialized -> emptyList()

            // Inline header/footer spinners while a page is loading above or below the window.
            is LCE.Content -> window.toListItems(
                pagination = paginationType,
                operationName = LOAD_OPERATION_NAME,
            ) { _, song -> content(song) }
        }

    private fun content(song: Song) = ImageNameCaptionListModel(
        dataId = song.id,
        name = song.name,
        caption = song.gameName,
        sourceInfo = SourceInfo(
            PdfConfigById(
                documentId = song.id,
                isAltSelected = false,
                pageNumber = 0,
                pdfSize = PdfSize.THUMBNAIL,
                cacheVersion = song.lastModifiedOnServer,
            )
        ),
        imagePlaceholder = Icon.Description,
        clickAction = Action.SongClicked(song.id),
    )

    private companion object {
        const val LOAD_OPERATION_NAME = "songs.list"
        const val LOADING_ITEM_COUNT = 10
    }
}
