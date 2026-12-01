package com.vgleadsheets.remaster.home.modules

import com.vgleadsheets.model.Game
import com.vgleadsheets.model.IgdbImages
import com.vgleadsheets.model.history.GamePlayCount
import com.vgleadsheets.remaster.home.Action
import com.vgleadsheets.remaster.home.HomeModule
import com.vgleadsheets.remaster.home.HomeModuleState
import com.vgleadsheets.remaster.home.Priority
import com.vgleadsheets.remaster.home.ageOfMillis
import com.vgleadsheets.remaster.home.RandomProvider
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.strings.VglsStringId
import kotlinx.coroutines.flow.map
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.GridImageListModel
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.time.TimeProvider
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import dev.zacsweers.metro.Inject

class MostPlaysGamesModule @Inject constructor(
    private val songHistoryRepository: SongHistoryRepository,
    private val stringProvider: StringProvider,
    private val randomProvider: RandomProvider,
    private val timeProvider: TimeProvider,
    delayManager: DelayManager,
) : HomeModule(
    priority = Priority.MID,
    delayManager,
) {
    override fun loadingType() = LoadingType.COVER

    override fun title() = stringProvider.getString(VglsStringId.HOME_SECTION_MOST_PLAYS_GAMES)

    override fun state() = songHistoryRepository
        .getMostPlaysGames()
        .map { list ->
            list.filter { it.first.playCount > 1 }
                .shuffled(randomProvider.randomFor("MostPlaysGamesModule"))
                .distinctBy { it.second.id }
        }
        .map { pairs ->
            LCE.Content(
                HomeModuleState(
                    moduleName = "MostPlaysGamesModule",
                    shouldShow = shouldShow(pairs),
                    title = title(),
                    items = pairs
                        .map { it.second }
                        .map { game ->
                            GridImageListModel(
                                dataId = game.id,
                                name = game.name,
                                sourceInfo = SourceInfo(game.imageUrl),
                                aspectRatio = IgdbImages.COVER_ASPECT_RATIO,
                                imagePlaceholder = Icon.Album,
                                clickAction = Action.MostPlaysGameClicked(game.id)
                            )
                        },
                )
            )
        }
        .withLoadingState()
        .withErrorState()

    @Suppress("ReturnCount")
    private fun shouldShow(pairs: List<Pair<GamePlayCount, Game>>): Boolean {
        if (pairs.size < MINIMUM_ITEMS) {
            return false
        }

        if (!pairs.areOldEnough()) {
            return false
        }

        return true
    }

    private fun List<Pair<GamePlayCount, Game>>.areOldEnough() = none {
        val recordAge = timeProvider.ageOfMillis(it.first.mostRecentPlay)
        val minimumAge = MINIMUM_AGE_DAYS.days
        recordAge < minimumAge
    }

    companion object {
        private const val MINIMUM_ITEMS = 5
        private const val MINIMUM_AGE_DAYS = 3L
    }
}
