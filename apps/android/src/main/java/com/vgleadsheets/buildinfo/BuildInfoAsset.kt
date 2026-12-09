package com.vgleadsheets.buildinfo

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import net.sigmabeta.sage.appinfo.AppInfo
import java.io.FileNotFoundException
import java.io.InputStream
import java.util.Properties

/**
 * Reads the build identity the app module's `generate<Variant>BuildInfoAsset` task packages as an asset, and the
 * version from the installed package. Neither is compiled in, so a new commit or CI branch never changes the
 * compiled code: only the packaged asset and manifest differ.
 */
object BuildInfoAsset {
    /** The asset's path, as the build script writes it. */
    const val FILE_NAME = "build-info.properties"

    /** Epoch milliseconds of the commit built; 0 in debug builds, absent when git could not say. */
    const val KEY_BUILD_TIME_MS = "buildTimeMs"

    /** The CI branch built, or [UNKNOWN_BRANCH]. */
    const val KEY_BUILD_BRANCH = "buildBranch"

    const val UNKNOWN_BRANCH = "Unknown"

    /**
     * [AppInfo] from the version and the build info asset's contents; a missing asset reads as no time and
     * [UNKNOWN_BRANCH].
     */
    fun appInfo(isDebug: Boolean, versionName: String, versionCode: Int, asset: InputStream?): AppInfo {
        val properties = Properties()
        asset?.use(properties::load)
        return AppInfo(
            isDebug = isDebug,
            versionName = versionName,
            versionCode = versionCode,
            buildTimeMs = properties.getProperty(KEY_BUILD_TIME_MS)?.trim()?.toLongOrNull(),
            buildBranch = properties.getProperty(KEY_BUILD_BRANCH)?.takeIf(String::isNotBlank) ?: UNKNOWN_BRANCH,
        )
    }

    /** [AppInfo] for the running app. */
    fun appInfo(context: Context, isDebug: Boolean): AppInfo {
        val packageInfo = context.packageInfo()
        val asset = try {
            context.assets.open(FILE_NAME)
        } catch (_: FileNotFoundException) {
            null
        }
        return appInfo(
            isDebug = isDebug,
            versionName = packageInfo.versionName.orEmpty(),
            versionCode = packageInfo.versionCodeInt(),
            asset = asset,
        )
    }

    private fun Context.packageInfo(): PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0)
    }

    private fun PackageInfo.versionCodeInt(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        longVersionCode.toInt()
    } else {
        @Suppress("DEPRECATION")
        versionCode
    }
}
