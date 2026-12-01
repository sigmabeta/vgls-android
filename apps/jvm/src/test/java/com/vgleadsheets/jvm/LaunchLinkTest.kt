package com.vgleadsheets.jvm

import org.junit.Assert.assertEquals
import org.junit.Test

class LaunchLinkTest {
    private val opened = mutableListOf<String>()
    private val invalid = mutableListOf<String>()

    private fun launch(vararg args: String, accept: Boolean = true) =
        openLaunchLink(
            args = arrayOf(*args),
            openLink = {
                opened += it
                accept
            },
            onInvalid = { invalid += it },
        )

    @Test
    fun noArgumentOpensNormally() {
        launch()
        assertEquals(emptyList<String>(), opened)
        assertEquals(emptyList<String>(), invalid)
    }

    @Test
    fun firstArgumentIsPassedVerbatim() {
        launch("vgleadsheets://games", "ignored")
        assertEquals(listOf("vgleadsheets://games"), opened)
        assertEquals(emptyList<String>(), invalid)
    }

    @Test
    fun rejectedArgumentIsReportedAndNothingElse() {
        launch("garbage", accept = false)
        assertEquals(listOf("garbage"), opened)
        assertEquals(listOf("garbage"), invalid)
    }
}
