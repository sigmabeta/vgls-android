package com.vgleadsheets.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vgleadsheets.strings.VglsStringId
import kotlinx.collections.immutable.ImmutableList
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.ui.composables.text
import net.sigmabeta.sage.ui.search.SearchScreen as SageSearchScreen

/** SAGE's search screen with VGLS's text, wired to the search ViewModel's actions. */
@Composable
fun SearchScreen(
    query: String,
    results: ImmutableList<ListModel>,
    actionSink: ActionSink,
    textFieldUpdater: (String) -> Unit,
    showDebug: Boolean,
    modifier: Modifier = Modifier,
) {
    SageSearchScreen(
        listItems = results,
        query = query,
        hint = VglsStringId.HINT_SEARCH.text(),
        clearContentDescription = VglsStringId.ACCY_CDESC_SEARCH_CLEAR.text(),
        backContentDescription = VglsStringId.ACCY_CDESC_TOPBAR_BACK.text(),
        onQueryChange = { newText ->
            textFieldUpdater(newText)
            actionSink.sendAction(SageAction.SearchQueryEntered(newText))
        },
        onClear = { actionSink.sendAction(SageAction.SearchClearClicked) },
        onBack = { actionSink.sendAction(SageAction.AppBack) },
        actionSink = actionSink,
        showDebug = showDebug,
        modifier = modifier,
    )
}
