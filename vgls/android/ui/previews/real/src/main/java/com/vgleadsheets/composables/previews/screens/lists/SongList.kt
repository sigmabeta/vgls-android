package com.vgleadsheets.composables.previews.screens.lists

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.testing.screenshot.DevicePreviews
import com.vgleadsheets.composables.previews.ListScreenPreview
import net.sigmabeta.sage.list.PagedWindow
import net.sigmabeta.sage.list.WidthClass
import com.vgleadsheets.model.generator.FakeModelGenerator
import net.sigmabeta.sage.ui.StringGenerator
import com.vgleadsheets.remaster.songs.list.State
import com.vgleadsheets.scaffold.currentWindowWidthClassSynthetic
import java.util.Random

@DevicePreviews
@Composable
internal fun SongList(
    darkTheme: Boolean = isSystemInDarkTheme(),
    syntheticWidthClass: WidthClass = currentWindowWidthClassSynthetic(),
) {
    val screenState = songScreenState()

    ListScreenPreview(
        screenState = screenState,
        syntheticWidthClass = syntheticWidthClass,
        darkTheme = darkTheme
    )
}

@DevicePreviews
@Composable
internal fun SongListLoading(
    darkTheme: Boolean = isSystemInDarkTheme(),
    syntheticWidthClass: WidthClass = currentWindowWidthClassSynthetic(),
) {
    val screenState = loadingScreenState()

    ListScreenPreview(
        screenState = screenState,
        syntheticWidthClass = syntheticWidthClass,
        darkTheme = darkTheme
    )
}

@Suppress("MagicNumber")
private fun songScreenState(): State {
    val seed = 12345L
    val random = Random(seed)
    val modelGenerator = FakeModelGenerator(
        random,
        seed,
        StringGenerator(random)
    )

    val songs = modelGenerator.randomSongs()

    val screenState = State(
        window = PagedWindow(content = LCE.Content(songs)),
    )
    return screenState
}

private fun loadingScreenState() = State(
    window = PagedWindow(content = LCE.Loading("songs.list")),
)
