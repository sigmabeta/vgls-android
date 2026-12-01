package com.vgleadsheets.composables.subs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import net.sigmabeta.sage.ui.composables.subs.LocalFirstContentReporter

/**
 * Tells the host the app is showing content, on the same terms as SAGE's `CrossfadeImage`: the first
 * time this composes, whether or not the sheet itself has loaded. Loading placeholders never call it.
 * The host's reporter (benchmark build only, absent on desktop) reports once, so every call is cheap.
 */
@Composable
internal fun ReportFirstContent() {
    val reportFirstContent = LocalFirstContentReporter.current
    if (reportFirstContent != null) {
        LaunchedEffect(reportFirstContent) { reportFirstContent() }
    }
}
