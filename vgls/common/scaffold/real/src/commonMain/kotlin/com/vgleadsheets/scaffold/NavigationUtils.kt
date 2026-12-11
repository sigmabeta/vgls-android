package com.vgleadsheets.scaffold

import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import net.sigmabeta.sage.list.WidthClass
import net.sigmabeta.sage.ui.list.fromDp

/** Compact windows get a bottom bar; wider windows get a nav rail. */
fun navSuiteTypeFor(widthClass: WidthClass): NavigationSuiteType = if (widthClass == WidthClass.COMPACT) {
        NavigationSuiteType.NavigationBar
    } else {
        NavigationSuiteType.NavigationRail
    }

/** The current window's [WidthClass], derived from the multiplatform [LocalWindowInfo]. */
@Composable
fun currentWindowWidthClassSynthetic(): WidthClass {
    val windowInfo = LocalWindowInfo.current
    val widthDp = with(LocalDensity.current) { windowInfo.containerSize.width.toDp() }
    return WidthClass.fromDp(widthDp)
}
