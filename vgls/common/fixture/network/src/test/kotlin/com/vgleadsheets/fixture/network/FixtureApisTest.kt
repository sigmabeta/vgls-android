package com.vgleadsheets.fixture.network

import com.vgleadsheets.fixture.FixtureConstants
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.time.Instant

class FixtureApisTest {
    @Test
    fun theCatalogWasLastUpdatedAtTheFixtureClock() = runBlocking {
        val reported = Instant.parse(FixtureVglsApi.getLastUpdateTime().last_updated)

        assertEquals(FixtureConstants.CLOCK_MS, reported.toEpochMilliseconds())
    }

    @Test
    fun noDigestIsServed() = runBlocking {
        try {
            FixtureVglsApi.getDigest()
            fail("expected the digest to be refused")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message!!.contains("digest"))
        }
    }

    @Test
    fun noSheetIsServed() = runBlocking {
        try {
            NoNetworkSheetDownloadApi.downloadFile("Fixture-0001", "C")
            fail("expected the download to be refused")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message!!.contains("network"))
        }
    }
}
