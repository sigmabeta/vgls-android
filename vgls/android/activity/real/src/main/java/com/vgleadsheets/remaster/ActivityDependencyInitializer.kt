package com.vgleadsheets.remaster

import coil3.ImageLoader
import com.vgleadsheets.versions.AppVersionManager
import dev.zacsweers.metro.Inject

@Inject
class ActivityDependencyInitializer(
    val imageLoader: ImageLoader,
    val appVersionManager: AppVersionManager,
)
