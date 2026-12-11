package com.vgleadsheets.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.vgleadsheets.strings.VglsStringId
import kotlinx.collections.immutable.persistentListOf
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.ui.composables.LocalSageStringProvider
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SearchScreenTest {
    private val strings = FakeStringProvider.ids()

    private fun ComposeUiTest.render(
        query: () -> String,
        onText: (String) -> Unit = {},
        actions: MutableList<SageAction> = mutableListOf(),
    ) = setContent {
        CompositionLocalProvider(LocalSageStringProvider provides strings) {
            MaterialTheme {
                Box(Modifier.width(400.dp).height(800.dp)) {
                    SearchScreen(
                        query = query(),
                        results = persistentListOf(),
                        actionSink = { actions += it },
                        textFieldUpdater = onText,
                        showDebug = false,
                    )
                }
            }
        }
    }

    private fun ComposeUiTest.selection(): TextRange =
        onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]

    @Test
    fun `returning to the screen with a query puts the cursor at its end`() = runComposeUiTest {
        render(query = { "zelda" })
        assertEquals(TextRange(5), selection())
    }

    @Test
    fun `a query picked from the history puts the cursor at its end`() = runComposeUiTest {
        var query by mutableStateOf("ze")
        render(query = { query })
        query = "from history"
        waitForIdle()
        assertEquals(TextRange(12), selection())
    }

    @Test
    fun `typing updates the box and sends the query`() = runComposeUiTest {
        var query by mutableStateOf("zeld")
        val actions = mutableListOf<SageAction>()
        render(query = { query }, onText = { query = it }, actions = actions)
        onNode(hasSetTextAction()).performTextInput("a")
        waitForIdle()
        assertEquals("zelda", query)
        assertEquals(listOf<SageAction>(SageAction.SearchQueryEntered("zelda")), actions.toList())
        assertEquals(TextRange(5), selection())
    }

    @Test
    fun `the back and clear buttons send their actions`() = runComposeUiTest {
        val actions = mutableListOf<SageAction>()
        render(query = { "zelda" }, actions = actions)
        onNodeWithContentDescription(strings.getString(VglsStringId.ACCY_CDESC_TOPBAR_BACK)).performClick()
        onNodeWithContentDescription(strings.getString(VglsStringId.ACCY_CDESC_SEARCH_CLEAR)).performClick()
        assertEquals(listOf(SageAction.AppBack, SageAction.SearchClearClicked), actions.toList())
    }
}
