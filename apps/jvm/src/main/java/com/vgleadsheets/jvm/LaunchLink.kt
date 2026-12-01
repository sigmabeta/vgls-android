package com.vgleadsheets.jvm

/**
 * Hands the first launch argument, if any, to [openLink] (the shared parser lives behind it, so
 * there is no desktop-specific parsing). A missing or rejected argument is not an error: the app
 * just opens normally, and a rejected one is reported to [onInvalid].
 */
internal fun openLaunchLink(
    args: Array<String>,
    openLink: (String) -> Boolean,
    onInvalid: (String) -> Unit,
) {
    val text = args.firstOrNull() ?: return
    if (!openLink(text)) onInvalid(text)
}
