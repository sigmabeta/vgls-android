package com.vgleadsheets.ui.licenses

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.kevinnzou.web.WebView
import com.kevinnzou.web.rememberWebViewState
import net.sigmabeta.sage.ui.composables.EmptyListIndicator
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.ui.composables.text
import net.sigmabeta.sage.components.ErrorStateListModel
import net.sigmabeta.sage.ui.list.LocalListSideInsets

@Composable
actual fun LicenseScreen(
    state: State,
    modifier: Modifier,
) {
    Box(
        // Not a SAGE list screen: keep the page clear of side cutouts and the landscape nav bar.
        modifier = modifier.windowInsetsPadding(LocalListSideInsets.current)
    ) {
        val url = state.licensePageUrl ?: return
        val webState = rememberWebViewState(url)

        if (webState.errorsForCurrentRequest.isEmpty()) {
            WebView(
                state = webState,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val errorMessage = webState.errorsForCurrentRequest.joinToString(separator = ";\n") {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    it.error.description
                } else {
                    it.error.toString()
                }
            }

            EmptyListIndicator(
                model = ErrorStateListModel(
                    failedOperationName = "webpageLoad",
                    errorString = VglsStringId.ERROR_WEBVIEW_FAILED.text(),
                    error = RuntimeException(errorMessage),
                ),
                showDebug = false,
                modifier = Modifier
                    .align(Alignment.Center),
            )
        }
    }
}
