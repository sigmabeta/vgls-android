package com.vgleadsheets.fixture.network

import com.vgleadsheets.fixture.FixtureConstants
import com.vgleadsheets.network.VglsApi
import com.vgleadsheets.network.model.ApiDigest
import com.vgleadsheets.network.model.ApiTime
import kotlin.time.Instant

/**
 * The VGLS API as the Fixture sees it: the catalog was last updated at the Fixture clock, which is
 * also when the Fixture databases say they were, so the launch-time check finds nothing newer and
 * never asks for the digest.
 */
object FixtureVglsApi : VglsApi {
    override suspend fun getDigest(): ApiDigest =
        error("The Fixture serves no digest: the app should not be updating its catalog.")

    override suspend fun getLastUpdateTime(): ApiTime =
        ApiTime(Instant.fromEpochMilliseconds(FixtureConstants.CLOCK_MS).toString())
}
