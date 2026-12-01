package com.vgleadsheets.remaster

import android.app.Activity

/**
 * Makes the callback an Activity's Compose tree invokes when it shows its first content, or null when
 * the build does not measure startup (everything but the benchmark build). Called once per Activity
 * instance, so each recreated Activity reports on its own.
 *
 * It is a seam so this module stays the same in every build type: the app module binds a different
 * implementation per variant.
 */
fun interface FirstContentReporterFactory {
    fun create(activity: Activity): (() -> Unit)?
}
