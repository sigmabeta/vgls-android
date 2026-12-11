package com.vgleadsheets.scaffold

import com.vgleadsheets.topbar.TopBarState
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.ui.composables.TopBarScroll

data class TopBarConfig(
    val state: TopBarState,
    val scroll: TopBarScroll,
    val handleAction: (SageAction) -> Unit,
)
