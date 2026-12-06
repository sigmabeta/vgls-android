package com.vgleadsheets.jvm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DesktopVersionTest {
    private fun read(text: String) = DesktopVersion.read(text.byteInputStream())

    @Test
    fun readsTheNameAndCodeTheBuildWrites() {
        assertEquals(DesktopVersion("2.2.1.92", 221999227), read("versionName=2.2.1.92\nversionCode=221999227\n"))
    }

    @Test
    fun missingOrBrokenValuesReadAsNothing() {
        assertNull(read("versionCode=221999227\n"))
        assertNull(read("versionName=2.2.1.92\n"))
        assertNull(read("versionName=2.2.1.92\nversionCode=many\n"))
    }

    @Test
    fun theBuildPutsTheVersionOnTheClasspath() {
        // Tests run from the build's own classpath, so the generated resource is there.
        assertNotEquals(DesktopVersion.UNKNOWN, DesktopVersion.load())
    }
}
