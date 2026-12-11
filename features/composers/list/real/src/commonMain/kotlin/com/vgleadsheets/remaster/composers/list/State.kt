package com.vgleadsheets.remaster.composers.list

import com.vgleadsheets.model.Composer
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
    val window: PagedWindow<Composer> = PagedWindow(),
) : ListState() {
    override val columnType = ColumnType.Regular(160)

    override val paginationType = PaginationType.Standard()

    override fun title(stringProvider: StringProvider) = TitleBarModel(
        title = stringProvider.getString(VglsStringId.SCREEN_TITLE_BROWSE_COMPOSERS)
    )

    override fun toListItems(stringProvider: StringProvider): List<ListModel> =
        when (val loaded = window.content) {
            is LCE.Error -> error(LOAD_OPERATION_NAME, loaded.error)

            is LCE.Loading -> loading(
                operationName = loaded.operationName,
                loadingType = LoadingType.SQUARE,
                loadingItemCount = LOADING_ITEM_COUNT,
                loadingWithHeader = false,
            )

            LCE.Uninitialized -> emptyList()

            // Inline header/footer spinners while a page is loading above or below the window.
            is LCE.Content -> window.toListItems(
                pagination = paginationType,
                operationName = LOAD_OPERATION_NAME,
            ) { _, composer -> content(composer) }
        }

    private fun content(composer: Composer) = GridImageListModel(
        dataId = composer.id,
        name = composer.name,
        sourceInfo = SourceInfo.ofUrls(composer.imageUrls),
        imagePlaceholder = Icon.Person,
        clickAction = Action.ComposerClicked(composer.id),
    )

    private companion object {
        const val LOAD_OPERATION_NAME = "composers.list"
        const val LOADING_ITEM_COUNT = 10
    }
}
