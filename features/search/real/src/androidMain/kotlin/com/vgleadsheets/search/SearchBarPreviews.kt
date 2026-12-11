package com.vgleadsheets.search

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.ui.theme.AppTheme
import net.sigmabeta.sage.ui.composables.text
import net.sigmabeta.sage.ui.search.SearchField

@Preview
@Composable
private fun EmptyState() {
    Sample("", darkTheme = false)
}

@Preview
@Composable
private fun TextEntered() {
    Sample(SAMPLE_QUERY, darkTheme = false)
}

@Preview(uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun EmptyStateDark() {
    Sample("", darkTheme = true)
}

@Preview(uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun TextEnteredDark() {
    Sample(SAMPLE_QUERY, darkTheme = true)
}

@Composable
private fun Sample(text: String, darkTheme: Boolean) {
    AppTheme(darkTheme = darkTheme) {
        Box(
            modifier = Modifier.background(
                color = MaterialTheme.colorScheme.background
            )
        ) {
            SearchField(
                text = text,
                hint = VglsStringId.HINT_SEARCH.text(),
                clearContentDescription = VglsStringId.ACCY_CDESC_SEARCH_CLEAR.text(),
                backContentDescription = VglsStringId.ACCY_CDESC_TOPBAR_BACK.text(),
                onValueChange = { },
                onClear = { },
                onBack = { },
            )
        }
    }
}

private const val SAMPLE_QUERY = "Xenoblade Chronicles 3: Future Redeemed"
