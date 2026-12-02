package com.vgleadsheets.ui.list

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.compose.LocalLifecycleOwner
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.ui.voyager.LocalScreenLifecycleOwner
import net.sigmabeta.sage.ui.voyager.ScreenLifecycleEffect
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The shell hands screens the host's lifecycle owner as [LocalScreenLifecycleOwner]; a screen must
 * still get its Resume and Pause pair from the desktop host's own owner.
 */
@OptIn(ExperimentalTestApi::class)
class HostLifecycleTest {
    @Test
    fun `a screen under the host lifecycle owner resumes on entry and pauses on leaving`() = runComposeUiTest {
        val actions = mutableListOf<SageAction>()
        val sink = ActionSink { actions += it }
        var shown by mutableStateOf(true)

        setContent {
            CompositionLocalProvider(LocalScreenLifecycleOwner provides LocalLifecycleOwner.current) {
                if (shown) ScreenLifecycleEffect(sink)
            }
        }
        waitForIdle()
        assertEquals(listOf<SageAction>(SageAction.Resume), actions)

        shown = false
        waitForIdle()
        assertEquals(listOf<SageAction>(SageAction.Resume, SageAction.Pause), actions)
    }
}
