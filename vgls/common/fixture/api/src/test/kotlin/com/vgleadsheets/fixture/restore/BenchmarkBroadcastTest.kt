package com.vgleadsheets.fixture.restore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkBroadcastTest {
    private val resetNothingChanged =
        "RESET_READY hash=abc activitiesGone=true imageMemoryCleared=none userContentPasses=1 changedTables=none"

    private fun ready(hash: String) = FixtureReady(hash, "FIXTURE_READY hash=$hash")

    private fun completed(result: Int, data: String?) = buildString {
        appendLine("Broadcasting: Intent { flg=0x20 cmp=com.vgleadsheets.benchmark/.BenchmarkRestoreReceiver }")
        append("Broadcast completed: result=$result")
        if (data != null) append(", data=\"$data\"")
        appendLine()
    }

    @Test
    fun `restore output yields the hash the app reports`() {
        val output = completed(-1, "FIXTURE_READY hash=e27d2aea93f4 clockMs=1773576000000 catalogVersion=19")

        val ready = BenchmarkBroadcast.requireFixtureReady(output)

        assertEquals("e27d2aea93f4", ready.hash)
        assertTrue(ready.data.startsWith("FIXTURE_READY hash=e27d2aea93f4"))
    }

    @Test
    fun `a failed restore is refused with the app's own words`() {
        val output = completed(0, "FIXTURE_FAILED FixtureRestoreException: no manifest")

        val failure = assertThrows(IllegalStateException::class.java) { BenchmarkBroadcast.requireFixtureReady(output) }

        assertTrue(failure.message, "FIXTURE_FAILED FixtureRestoreException: no manifest" in failure.message.orEmpty())
    }

    @Test
    fun `a receiver that never ran is refused`() {
        // Not installed, or the broadcast was dropped for a stopped package: no completion line at all.
        val output = "Broadcasting: Intent { cmp=com.vgleadsheets.benchmark/.BenchmarkRestoreReceiver }\n"

        assertThrows(IllegalStateException::class.java) { BenchmarkBroadcast.requireFixtureReady(output) }
    }

    @Test
    fun `a ready line with a result code that is not ok is refused`() {
        val output = completed(0, "FIXTURE_READY hash=abc123 clockMs=1")

        assertThrows(IllegalStateException::class.java) { BenchmarkBroadcast.requireFixtureReady(output) }
    }

    @Test
    fun `a ready line with no hash is refused`() {
        assertThrows(IllegalStateException::class.java) {
            BenchmarkBroadcast.requireFixtureReady(completed(-1, "FIXTURE_READY clockMs=1"))
        }
    }

    @Test
    fun `reset output yields the changed tables`() {
        val output = completed(
            -1,
            "RESET_READY hash=abc activitiesGone=true imageMemoryCleared=1048576B userContentPasses=1 " +
                "changedTables=song_history_entry,song_play_count",
        )

        val reset = BenchmarkBroadcast.requireResetReady(output)

        assertEquals(listOf("song_history_entry", "song_play_count"), reset.changedTables)
        assertEquals("abc", reset.hash)
    }

    @Test
    fun `reset with nothing changed has no tables`() {
        val output = completed(-1, resetNothingChanged)

        assertEquals(emptyList<String>(), BenchmarkBroadcast.requireResetReady(output).changedTables)
    }

    @Test
    fun `a failed reset must fail the caller`() {
        val output = completed(0, "RESET_FAILED IllegalStateException: An activity was still alive after 5 s")

        val failure = assertThrows(IllegalStateException::class.java) { BenchmarkBroadcast.requireResetReady(output) }

        assertTrue(failure.message, "An activity was still alive" in failure.message.orEmpty())
    }

    @Test
    fun `a reset ready from another fixture is not mistaken for a restore`() {
        val output = completed(-1, resetNothingChanged)

        assertThrows(IllegalStateException::class.java) { BenchmarkBroadcast.requireFixtureReady(output) }
    }

    @Test
    fun `the recorder keeps the first hash and accepts it again`() {
        val recorder = FixtureHashRecorder()

        recorder.record(ready("aa11"))
        recorder.record(ready("aa11"))

        assertEquals("aa11", recorder.hash())
    }

    @Test
    fun `the recorder refuses a second Fixture in one run`() {
        val recorder = FixtureHashRecorder()
        recorder.record(ready("aa11"))

        assertThrows(IllegalStateException::class.java) { recorder.record(ready("bb22")) }
    }

    @Test
    fun `the recorder refuses to answer before the app has reported`() {
        assertThrows(IllegalStateException::class.java) { FixtureHashRecorder().hash() }
    }
}
