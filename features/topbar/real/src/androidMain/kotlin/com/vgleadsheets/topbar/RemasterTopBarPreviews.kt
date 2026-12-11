package com.vgleadsheets.topbar

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.vgleadsheets.ui.theme.AppTheme
import net.sigmabeta.sage.ui.composables.rememberTopBarScroll
import net.sigmabeta.sage.components.TitleBarModel

@Preview
@Composable
private fun PreviewLight() {
    AppTheme {
        PreviewContent()
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PreviewDark() {
    AppTheme {
        PreviewContent()
    }
}

@Composable
private fun PreviewContent() {
    RemasterTopBar(
        state = TopBarState(
            model = TitleBarModel(
                title = "VGLeadSheets",
                subtitle = "A cool app",
            )
        ),
        scroll = rememberTopBarScroll(),
        handleAction = {},
    )
}
