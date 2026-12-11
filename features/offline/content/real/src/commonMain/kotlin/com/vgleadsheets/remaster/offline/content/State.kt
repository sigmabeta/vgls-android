package com.vgleadsheets.remaster.offline.content

import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.IgdbImages
import com.vgleadsheets.model.Song
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.EmptyStateListModel
import net.sigmabeta.sage.components.ImageNameCaptionListModel
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.SectionHeaderListModel
import net.sigmabeta.sage.components.GridImageListModel
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.list.ColumnType
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

@Suppress("MagicNumber")
data class State(
    val offlineSongs: LCE<List<Song>> = LCE.Uninitialized,
    val offlineGames: LCE<List<Game>> = LCE.Uninitialized,
    val offlineComposers: LCE<List<Composer>> = LCE.Uninitialized,
) : ListState() {
    override val columnType = ColumnType.Regular(160)

    override fun title(stringProvider: StringProvider) = TitleBarModel(
        title = stringProvider.getString(VglsStringId.SCREEN_TITLE_OFFLINE),
        shouldShowBack = true
    )

    override fun toListItems(stringProvider: StringProvider): List<ListModel> {
        val results = listOf(
            songsToListItems(offlineSongs, stringProvider),
            gamesToListItems(offlineGames, stringProvider),
            composersToListItems(offlineComposers, stringProvider),
        ).flatten()

        if (results.isEmpty()) {
            return listOf(
                EmptyStateListModel(
                    icon = Icon.OfflineOutline,
                    explanation = stringProvider.getString(VglsStringId.CTA_OFFLINE),
                    showCrossOut = false
                )
            )
        }
        return results
    }

    private fun songsToListItems(
        songs: LCE<List<Song>>,
        stringProvider: StringProvider
    ) = songs.withStandardErrorAndLoading(
        loadingType = LoadingType.TEXT_CAPTION_IMAGE,
        loadingItemCount = 2,
    ) {
        if (data.isEmpty()) {
            return@withStandardErrorAndLoading emptyList()
        }

        listOf(
            SectionHeaderListModel(stringProvider.getString(VglsStringId.SECTION_HEADER_SEARCH_SONGS))
        ) + data.map { item ->
            ImageNameCaptionListModel(
                dataId = item.id,
                name = item.name,
                caption = item.gameName,
                sourceInfo = SourceInfo(
                    PdfConfigById(
                        documentId = item.id,
                        isAltSelected = false,
                        pageNumber = 0,
                        pdfSize = PdfSize.THUMBNAIL,
                        cacheVersion = item.lastModifiedOnServer,
                    )
                ),
                imagePlaceholder = Icon.Description,
                clickAction = Action.SongClicked(item.id),
            )
        }
    }

    private fun gamesToListItems(
        games: LCE<List<Game>>,
        stringProvider: StringProvider
    ) = games.withStandardErrorAndLoading(
        loadingType = LoadingType.COVER,
        loadingItemCount = 2
    ) {
        if (data.isEmpty()) {
            return@withStandardErrorAndLoading emptyList()
        }

        listOf(
            SectionHeaderListModel(
                stringProvider.getString(VglsStringId.SECTION_HEADER_SEARCH_GAMES)
            )
        ) + data.map { game ->
            GridImageListModel(
                dataId = game.id + ID_OFFSET_GAME,
                name = game.name,
                sourceInfo = SourceInfo(game.imageUrl),
                aspectRatio = IgdbImages.COVER_ASPECT_RATIO,
                imagePlaceholder = Icon.Album,
                clickAction = Action.GameClicked(game.id),
            )
        }
    }

    private fun composersToListItems(
        composers: LCE<List<Composer>>,
        stringProvider: StringProvider
    ) = composers.withStandardErrorAndLoading(
        loadingType = LoadingType.SQUARE,
        loadingItemCount = 2
    ) {
        if (data.isEmpty()) {
            return@withStandardErrorAndLoading emptyList()
        }

        listOf(
            SectionHeaderListModel(
                stringProvider.getString(VglsStringId.SECTION_HEADER_SEARCH_COMPOSERS)
            )
        ) + data.map { composer ->
            GridImageListModel(
                dataId = composer.id + ID_OFFSET_COMPOSER,
                name = composer.name,
                sourceInfo = SourceInfo.ofUrls(composer.imageUrls),
                imagePlaceholder = Icon.Person,
                clickAction = Action.ComposerClicked(composer.id),
            )
        }
    }

    companion object {
        private const val ID_OFFSET_GAME = 1_000L
        private const val ID_OFFSET_COMPOSER = 1_000_000L
    }
}
