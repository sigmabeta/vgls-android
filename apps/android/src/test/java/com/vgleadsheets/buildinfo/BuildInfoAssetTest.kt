package com.vgleadsheets.buildinfo

import net.sigmabeta.sage.appinfo.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The asset texts below are what `generate<Variant>BuildInfoAsset` writes (sorted keys, no comment line); the
 * expected [AppInfo]s are what the app reported when these values were BuildConfig fields.
 */
class BuildInfoAssetTest {
    @Test
    fun `a debug build reports no build time and an unknown branch`() {
        val appInfo = read(
            isDebug = true,
            versionName = "0.1.0",
            versionCode = 1,
            asset = "buildBranch=Unknown\nbuildTimeMs=0\n",
        )

        assertEquals(
            AppInfo(isDebug = true, versionName = "0.1.0", versionCode = 1, buildTimeMs = 0L, buildBranch = "Unknown"),
            appInfo,
        )
    }

    @Test
    fun `a release build reports the commit time and the CI branch`() {
        val appInfo = read(
            isDebug = false,
            versionName = "3.1.0.42",
            versionCode = 3010421,
            asset = "buildBranch=beta\nbuildTimeMs=1765180800000\n",
        )

        assertEquals(
            AppInfo(
                isDebug = false,
                versionName = "3.1.0.42",
                versionCode = 3010421,
                buildTimeMs = 1_765_180_800_000L,
                buildBranch = "beta",
            ),
            appInfo,
        )
    }

    @Test
    fun `a pull request branch name reads back unchanged`() {
        val appInfo = readRelease("buildBranch=99/merge\nbuildTimeMs=1\n")

        assertEquals("99/merge", appInfo.buildBranch)
    }

    @Test
    fun `a release build outside CI reports an unknown branch`() {
        val appInfo = readRelease("buildBranch=Unknown\nbuildTimeMs=1\n")

        assertEquals("Unknown", appInfo.buildBranch)
    }

    @Test
    fun `a build whose commit time git could not read reports no time`() {
        val appInfo = readRelease("buildBranch=beta\n")

        assertEquals(null, appInfo.buildTimeMs)
    }

    @Test
    fun `a missing asset reads as no time and an unknown branch`() {
        val appInfo =
            BuildInfoAsset.appInfo(isDebug = false, versionName = "3.1.0.42", versionCode = 3_010_421, asset = null)

        assertEquals(null, appInfo.buildTimeMs)
        assertEquals(BuildInfoAsset.UNKNOWN_BRANCH, appInfo.buildBranch)
    }

    private fun readRelease(asset: String): AppInfo =
        read(isDebug = false, versionName = "3.1.0.42", versionCode = 3_010_421, asset = asset)

    private fun read(
        isDebug: Boolean,
        versionName: String,
        versionCode: Int,
        asset: String,
    ): AppInfo =
        BuildInfoAsset.appInfo(
            isDebug = isDebug,
            versionName = versionName,
            versionCode = versionCode,
            asset = asset.byteInputStream(Charsets.ISO_8859_1),
        )
}
