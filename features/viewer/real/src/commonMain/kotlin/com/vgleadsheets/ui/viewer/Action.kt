package com.vgleadsheets.ui.viewer

import net.sigmabeta.sage.appcomm.SageAction

sealed class Action : SageAction() {
    data object ScreenClicked : Action()
    data object PrevButtonClicked : Action()
    data object NextButtonClicked : Action()
    data object LeftArrowPressed : Action()
    data object RightArrowPressed : Action()

    /** The page strip moved its Focused page to the 0-based [page]. */
    data class FocusedPageChanged(val page: Int) : Action()
}
