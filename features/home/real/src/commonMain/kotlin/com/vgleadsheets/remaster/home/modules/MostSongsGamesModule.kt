package com.vgleadsheets.remaster.home.modules

import com.vgleadsheets.model.IgdbImages
import com.vgleadsheets.remaster.home.Action
import com.vgleadsheets.remaster.home.HomeModule
import com.vgleadsheets.remaster.home.HomeModuleState
import com.vgleadsheets.remaster.home.Priority
import com.vgleadsheets.remaster.home.RandomProvider
import com.vgleadsheets.repository.GameRepository
import com.vgleadsheets.strings.VglsStringId
import kotlinx.coroutines.flow.map
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.GridImageListModel
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider
import dev.zacsweers.metro.Inject

class MostSongsGamesModule @Inject constructor(
    private val gameRepository: GameRepository,
    private val stringProvider: StringProvider,
    private val randomProvider: RandomProvider,
    delayManager: DelayManager,
) : HomeModule(
    priority = Priority.LOW,
    delayManager,
) {
    override fun loadingType() = LoadingType.COVER

    override fun title() = stringProvider.getString(VglsStringId.HOME_SECTION_MOST_SONGS_GAMES)

    @Suppress("MagicNumber")
    override fun state() = gameRepository
        .getMostSongsGames()
        .map { it.shuffled(randomProvider.randomFor("MostSongsGamesModule")).take(10) }
        .map { games ->
            LCE.Content(
                HomeModuleState(
                    moduleName = "MostSongsGamesModule",
                    shouldShow = games.isNotEmpty(),
                    title = title(),
                    items = games.map { game ->
                        GridImageListModel(
                            dataId = game.id,
                            name = game.name,
                            sourceInfo = SourceInfo(game.imageUrl),
                            aspectRatio = IgdbImages.COVER_ASPECT_RATIO,
                            imagePlaceholder = Icon.Album,
                            clickAction = Action.MostSongsGameClicked(game.id)
                        )
                    },
                )
            )
        }
        .withLoadingState()
        .withErrorState()
}
