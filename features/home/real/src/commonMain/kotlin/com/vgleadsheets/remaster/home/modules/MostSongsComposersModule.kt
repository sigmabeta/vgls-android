package com.vgleadsheets.remaster.home.modules

import com.vgleadsheets.remaster.home.Action
import com.vgleadsheets.remaster.home.HomeModule
import com.vgleadsheets.remaster.home.HomeModuleState
import com.vgleadsheets.remaster.home.Priority
import com.vgleadsheets.remaster.home.RandomProvider
import com.vgleadsheets.repository.ComposerRepository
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

class MostSongsComposersModule @Inject constructor(
    private val composerRepository: ComposerRepository,
    private val stringProvider: StringProvider,
    private val randomProvider: RandomProvider,
    delayManager: DelayManager,
) : HomeModule(
    priority = Priority.LOW,
    delayManager,
) {
    override fun loadingType() = LoadingType.SQUARE

    override fun title() = stringProvider.getString(VglsStringId.HOME_SECTION_MOST_SONGS_COMPOSERS)

    @Suppress("MagicNumber")
    override fun state() = composerRepository
        .getMostSongsComposers()
        .map { it.shuffled(randomProvider.randomFor("MostSongsComposersModule")).take(10) }
        .map { composers ->
            LCE.Content(
                HomeModuleState(
                    moduleName = "MostSongsComposersModule",
                    shouldShow = composers.isNotEmpty(),
                    title = title(),
                    items = composers.map { composer ->
                        GridImageListModel(
                            dataId = composer.id,
                            name = composer.name,
                            sourceInfo = SourceInfo.ofUrls(composer.imageUrls),
                            imagePlaceholder = Icon.Person,
                            clickAction = Action.MostSongsComposerClicked(composer.id)
                        )
                    },
                )
            )
        }
        .withLoadingState()
        .withErrorState()
}
