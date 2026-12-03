package com.vgleadsheets.remaster.composers.detail

import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import com.vgleadsheets.strings.VglsStringId
import kotlinx.collections.immutable.toImmutableList
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.CtaListModel
import net.sigmabeta.sage.components.HeroImageListModel
import net.sigmabeta.sage.components.HorizontalScrollerListModel
import net.sigmabeta.sage.components.ImageNameListModel
import net.sigmabeta.sage.components.LabelValueListModel
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.SectionHeaderListModel
import net.sigmabeta.sage.components.SectionListModel
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.components.WideItemListModel
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.list.ColumnType
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider

@Suppress("MagicNumber")
data class State(
    val title: LCE<String> = LCE.Uninitialized,
    val composer: LCE<Composer> = LCE.Uninitialized,
    val songs: LCE<List<Song>> = LCE.Uninitialized,
    val games: LCE<List<Game>> = LCE.Uninitialized,
    val isFavorite: LCE<Boolean> = LCE.Uninitialized,
    val isAvailableOffline: LCE<Boolean> = LCE.Uninitialized,
) : ListState() {
    override val columnType = ColumnType.Staggered(320, false)

    override fun title(stringProvider: StringProvider) = if (composer is LCE.Content) {
        TitleBarModel(
            title = composer.data.name,
        )
    } else {
        TitleBarModel()
    }

    @Suppress("LongMethod")
    override fun toListItems(stringProvider: StringProvider): List<ListModel> {
        val composerModel = composerSection(stringProvider)
        val ctaModels = ctaSection(stringProvider)
        val gameModels = gameSection(stringProvider)
        val songModels = songSection(stringProvider)
        val aboutModel = aboutSection(stringProvider)

        return listOf(
            composerModel,
            ctaModels,
            gameModels,
            songModels,
            aboutModel
        )
    }

    private fun composerSection(stringProvider: StringProvider) = composer.sectionWithStandardErrorAndLoading(
        sectionName = SECTION_NAME_COMPOSER,
        loadingType = LoadingType.BIG_IMAGE,
        loadingItemCount = 1,
        loadingWithHeader = false,
    ) {
        val photoUrl = data.metadataPhotoUrl ?: data.photoUrl
        if (photoUrl != null) {
            listOf(
                HeroImageListModel(
                    sourceInfo = SourceInfo(photoUrl),
                    imagePlaceholder = Icon.Person,
                    contentDescription = stringProvider.getString(VglsStringId.ACCY_CDESC_HERO_COMPOSER),
                    clickAction = SageAction.Noop,
                )
            )
        } else {
            emptyList()
        }
    }

    private fun aboutSection(stringProvider: StringProvider): SectionListModel {
        // Attribution is a detail of an already-loaded composer, so don't show a loading skeleton
        // for it (unlike the hero/CTA/games/songs sections).
        val loadedComposer: LCE<Composer> = if (composer is LCE.Content) composer else LCE.Uninitialized

        return loadedComposer.sectionWithStandardErrorAndLoading(
            sectionName = SECTION_NAME_ABOUT,
        ) {
            data.aboutItems(stringProvider)
        }
    }

    /** The photo attribution rows, headed by an "About" header; empty when there's no credit. */
    private fun Composer.aboutItems(stringProvider: StringProvider): List<ListModel> {
        if (metadataPhotoUrl == null) return emptyList()

        val rows = listOfNotNull(
            metadataPhotoAuthor?.let { author ->
                LabelValueListModel(
                    label = stringProvider.getString(VglsStringId.LABEL_COMPOSER_PHOTO),
                    value = author,
                    clickAction = metadataPhotoSourceUrl
                        ?.let { Action.PhotoCreditClicked(it) }
                        ?: SageAction.Noop,
                    dataId = ID_ABOUT_PHOTO,
                )
            },
            metadataPhotoLicense?.let { license ->
                LabelValueListModel(
                    label = stringProvider.getString(VglsStringId.LABEL_COMPOSER_PHOTO_LICENSE),
                    value = license,
                    clickAction = metadataPhotoLicenseUrl
                        ?.let { Action.PhotoLicenseClicked(it) }
                        ?: SageAction.Noop,
                    dataId = ID_ABOUT_PHOTO_LICENSE,
                )
            },
        )

        if (rows.isEmpty()) return emptyList()

        return listOf(
            SectionHeaderListModel(
                stringProvider.getString(VglsStringId.SECTION_HEADER_ABOUT_COMPOSER)
            )
        ) + rows
    }

    private fun State.ctaSection(stringProvider: StringProvider) = composer.sectionWithStandardErrorAndLoading(
        sectionName = SECTION_NAME_CTA,
        loadingItemCount = 0,
        loadingWithHeader = false,
    ) {
        listOf(
            offlineCtaItem(stringProvider),
            favoriteCtaItem(stringProvider),
        ).flatten()
    }

    private fun gameSection(stringProvider: StringProvider) = games.sectionWithStandardErrorAndLoading(
        sectionName = SECTION_NAME_GAMES,
        loadingType = LoadingType.WIDE_ITEM,
        loadingHorizScrollable = true
    ) {
        listOf(
            SectionHeaderListModel(
                stringProvider.getString(VglsStringId.SECTION_HEADER_GAMES_FROM_COMPOSER)
            ),
            HorizontalScrollerListModel(
                dataId = VglsStringId.SECTION_HEADER_GAMES_FROM_COMPOSER.hashCode() + ID_PREFIX_SCROLLER_CONTENT,
                scrollingItems = data.map { game ->
                    WideItemListModel(
                        dataId = game.id + ID_PREFIX_GAMES,
                        name = game.name,
                        sourceInfo = SourceInfo(game.imageUrl),
                        imagePlaceholder = Icon.Album,
                        clickAction = Action.GameClicked(game.id),
                    )
                }.toImmutableList()
            )
        )
    }

    private fun songSection(stringProvider: StringProvider) = songs.sectionWithStandardErrorAndLoading(
        sectionName = SECTION_NAME_SONGS,
        loadingType = LoadingType.TEXT_IMAGE,
    ) {
        listOf(
            SectionHeaderListModel(
                stringProvider.getString(VglsStringId.SECTION_HEADER_SONGS_FROM_COMPOSER)
            )
        ) + data.map { song ->
            val sourceInfo = SourceInfo(
                PdfConfigById(
                    documentId = song.id,
                    pageNumber = 0,
                    isAltSelected = false,
                    pdfSize = PdfSize.THUMBNAIL,
                    cacheVersion = song.lastModifiedOnServer,
                )
            )

            ImageNameListModel(
                dataId = song.id + ID_PREFIX_SONGS,
                name = song.name,
                sourceInfo = sourceInfo,
                imagePlaceholder = Icon.Description,
                clickAction = Action.SongClicked(song.id)
            )
        }
    }

    @Suppress("MagicNumber")
    private fun favoriteCtaItem(
        stringProvider: StringProvider
    ) = isFavorite.withStandardErrorAndLoading(
        loadingType = LoadingType.TEXT_IMAGE,
        loadingWithHeader = false,
        loadingItemCount = 1
    ) {
        val (icon, label, action) = if (data) {
            Triple(
                Icon.FavoriteFilled,
                VglsStringId.CTA_FAVORITE_REMOVE,
                Action.RemoveFavoriteClicked,
            )
        } else {
            Triple(
                Icon.FavoriteEmpty,
                VglsStringId.CTA_FAVORITE_ADD,
                Action.AddFavoriteClicked,
            )
        }

        listOf(
            CtaListModel(
                icon = icon,
                name = stringProvider.getString(label),
                clickAction = action,
            )
        )
    }

    @Suppress("MagicNumber")
    private fun offlineCtaItem(
        stringProvider: StringProvider
    ) = isAvailableOffline.withStandardErrorAndLoading(
        loadingType = LoadingType.TEXT_IMAGE,
        loadingItemCount = 1,
        loadingWithHeader = false
    ) {
        val (icon, label, action) = if (data) {
            Triple(
                Icon.OfflineFilled,
                VglsStringId.CTA_OFFLINE_REMOVE,
                Action.DisableOfflineClicked,
            )
        } else {
            Triple(
                Icon.OfflineOutline,
                VglsStringId.CTA_OFFLINE_ADD,
                Action.EnableOfflineClicked,
            )
        }

        listOf(
            CtaListModel(
                icon = icon,
                name = stringProvider.getString(label),
                clickAction = action,
            )
        )
    }

    companion object {
        private const val SECTION_NAME_COMPOSER = "section.composer"
        private const val SECTION_NAME_GAMES = "section.game"
        private const val SECTION_NAME_CTA = "section.cta"
        private const val SECTION_NAME_SONGS = "section.song"
        private const val SECTION_NAME_ABOUT = "section.about"

        private const val ID_PREFIX_GAMES = 1_000_000L
        private const val ID_PREFIX_SONGS = 1_000_000_000L
        private const val ID_PREFIX_SCROLLER_CONTENT = 1_000_000_000_000L

        private const val ID_ABOUT_PHOTO = 1_000_000_000_000_000L
        private const val ID_ABOUT_PHOTO_LICENSE = 2_000_000_000_000_000L
    }
}
