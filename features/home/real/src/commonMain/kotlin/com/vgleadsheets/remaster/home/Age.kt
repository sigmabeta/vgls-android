package com.vgleadsheets.remaster.home

import net.sigmabeta.sage.time.TimeProvider
import kotlin.time.Duration
import kotlin.time.Instant

/** How long before [TimeProvider.now] the given epoch-millisecond timestamp was. */
fun TimeProvider.ageOfMillis(timestampMs: Long): Duration = now() - Instant.fromEpochMilliseconds(timestampMs)
