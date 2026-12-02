package com.vgleadsheets.ui.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.list.ColumnType
import net.sigmabeta.sage.list.ListStateActual
import net.sigmabeta.sage.list.WidthClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class ListScreenLayoutTest {
    private class Row(override val dataId: Long) : ListModel() {
        override val columns = 1
    }

    private val rows = (0L until 4L).map { Row(it) }

    private fun ComposeUiTest.render(columnType: ColumnType, widthClass: WidthClass) {
        setContent {
            Box(Modifier.width(900.dp).height(800.dp)) {
                ListScreenLayout(
                    state = ListStateActual(columnType = columnType, listItems = rows.toImmutableList()),
                    actionSink = ActionSink { },
                    showDebug = false,
                    widthClass = widthClass,
                    modifier = Modifier,
                    itemContent = Cell,
                )
            }
        }
    }

    private fun ComposeUiTest.bounds(id: Long) = onNodeWithTag("row-$id").fetchSemanticsNode().boundsInRoot

    @Test
    fun `a column too wide for the window renders a list instead of crashing`() = runComposeUiTest {
        // 320dp average compact width / 400dp columns is zero columns.
        render(ColumnType.Regular(400), WidthClass.COMPACT)

        assertEquals(bounds(0).left, bounds(1).left)
        assertTrue(bounds(1).top > bounds(0).top)
    }

    @Test
    fun `a column that fits twice renders a grid`() = runComposeUiTest {
        render(ColumnType.Regular(300), WidthClass.MEDIUM)

        assertEquals(bounds(0).top, bounds(1).top)
        assertTrue(bounds(1).left > bounds(0).left)
    }

    private companion object {
        val Cell: @Composable (ListModel, ActionSink, Boolean, Modifier, PaddingValues) -> Unit =
            { model, _, _, modifier, _ ->
                Box(modifier.fillMaxWidth().height(40.dp).testTag("row-${model.dataId}"))
            }
    }
}
