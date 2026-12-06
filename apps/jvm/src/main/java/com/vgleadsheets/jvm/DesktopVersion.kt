package com.vgleadsheets.jvm

import java.io.InputStream
import java.util.Properties

/**
 * The desktop app's version: SAGE's tag-derived name and code (platform digit 2), which the build writes to
 * [RESOURCE] (see `WriteDesktopVersion` in `apps/jvm/build.gradle.kts`).
 */
data class DesktopVersion(val name: String, val code: Int) {
    companion object {
        /** Where the build puts the version on the classpath. */
        const val RESOURCE = "/com/vgleadsheets/jvm/version.properties"

        /** What a build without the resource reports, such as a run from an IDE that skipped the build's task. */
        val UNKNOWN = DesktopVersion(name = "desktop", code = 1)

        /** The version on the classpath, or [UNKNOWN] when the resource is missing or unreadable. */
        fun load(): DesktopVersion = DesktopVersion::class.java.getResourceAsStream(RESOURCE)?.use(::read) ?: UNKNOWN

        /** Reads the `versionName` / `versionCode` properties the build writes; null if either is missing. */
        fun read(stream: InputStream): DesktopVersion? {
            val properties = Properties().apply { load(stream) }
            val name = properties.getProperty("versionName")?.takeIf { it.isNotBlank() }
            val code = properties.getProperty("versionCode")?.toIntOrNull()
            return if (name != null && code != null) DesktopVersion(name, code) else null
        }
    }
}
