package com.vgleadsheets.remaster.games.list

import com.vgleadsheets.model.Game
import com.vgleadsheets.model.IgdbImages
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.GridImageListModel
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.list.ColumnType
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.list.PagedWindow
import net.sigmabeta.sage.list.PaginationType
import net.sigmabeta.sage.list.toListItems
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

@Suppress("MagicNumber")
data class State(
    val window: PagedWindow<Game> = PagedWindow(),
) : ListState() {
    override val columnType = ColumnType.Regular(160)

    override val paginationType = PaginationType.Standard()

    override fun title(stringProvider: StringProvider) = TitleBarModel(
        title = stringProvider.getString(VglsStringId.SCREEN_TITLE_BROWSE_GAMES)
    )

    override fun toListItems(stringProvider: StringProvider): List<ListModel> =
        when (val loaded = window.content) {
            is LCE.Error -> error(LOAD_OPERATION_NAME, loaded.error)

            is LCE.Loading -> loading(
                operationName = loaded.operationName,
                loadingType = LoadingType.COVER,
                loadingItemCount = LOADING_ITEM_COUNT,
                loadingWithHeader = false,
            )

            LCE.Uninitialized -> emptyList()

            // Inline header/footer spinners while a page is loading above or below the window.
            is LCE.Content -> window.toListItems(
                pagination = paginationType,
                operationName = LOAD_OPERATION_NAME,
            ) { _, game -> content(game) }
        }

    private fun content(game: Game) = GridImageListModel(
        dataId = game.id,
        name = game.name,
        sourceInfo = SourceInfo(game.imageUrl),
        aspectRatio = IgdbImages.COVER_ASPECT_RATIO,
        imagePlaceholder = Icon.Album,
        clickAction = Action.GameClicked(game.id),
    )

    private companion object {
        const val LOAD_OPERATION_NAME = "games.list"
        const val LOADING_ITEM_COUNT = 10
    }
}
