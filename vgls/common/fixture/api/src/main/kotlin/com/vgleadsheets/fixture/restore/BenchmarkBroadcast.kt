package com.vgleadsheets.fixture.restore

/** What a restore reported: the Fixture hash and the app's whole `FIXTURE_READY` line, for a result's provenance. */
data class FixtureReady(val hash: String, val data: String)

/** What a reset reported: the Fixture it reset to and the user-content tables that had drifted. */
data class ResetReady(val hash: String, val changedTables: List<String>)

/**
 * Reads what `am broadcast` prints for the benchmark app's ordered broadcasts (see the restore and
 * reset receivers): `Broadcast completed: result=-1, data="FIXTURE_READY hash=..."`.
 *
 * The harness must act only on a positive ready signal. A receiver that never ran (not installed,
 * a stopped package that was not included) prints no completion line, and a failed one prints
 * `result=0`; both are errors here rather than something to measure through.
 */
object BenchmarkBroadcast {
    private const val RESULT_OK = -1
    private val completion = Regex("""Broadcast completed: result=(-?\d+)(?:, data="(.*)")?""")
    private val hashField = Regex("""\bhash=([0-9a-fA-F]+)""")
    private val changedTablesField = Regex("""\bchangedTables=(\S+)""")

    /** A restore's `FIXTURE_READY`: the Fixture hash is read from the app that will be measured. */
    fun requireFixtureReady(output: String): FixtureReady {
        val data = readyData(output, "FIXTURE_READY", "restore")
        val hash = hashField.find(data)?.groupValues?.get(1)
            ?: error("The restore reported FIXTURE_READY without a hash: $data")
        return FixtureReady(hash, data)
    }

    /** A reset's `RESET_READY`; anything else, including `RESET_FAILED`, fails the caller. */
    fun requireResetReady(output: String): ResetReady {
        val data = readyData(output, "RESET_READY", "reset")
        val hash = hashField.find(data)?.groupValues?.get(1)
            ?: error("The reset reported RESET_READY without a hash: $data")
        val tables = changedTablesField.find(data)?.groupValues?.get(1)
            ?: error("The reset reported RESET_READY without changedTables: $data")
        return ResetReady(hash, if (tables == "none") emptyList() else tables.split(','))
    }

    private fun readyData(output: String, marker: String, what: String): String {
        val match = completion.find(output)
            ?: error("The $what broadcast never completed; output was: ${output.trim()}")
        val result = match.groupValues[1].toInt()
        val data = match.groupValues[2]
        check(result == RESULT_OK && data.startsWith(marker)) {
            "The $what did not report $marker (result=$result, data=\"$data\")"
        }
        return data
    }
}

/**
 * Holds the Fixture hash the benchmark app reported, to be written into a result. It is the app's
 * own answer, never recomputed, so a result names the data the measured build actually held. Every
 * restore of one run must report the same hash.
 */
class FixtureHashRecorder {
    private var recorded: FixtureReady? = null

    fun record(ready: FixtureReady) {
        val previous = recorded
        check(previous == null || previous.hash == ready.hash) {
            "The app reported Fixture ${ready.hash} after reporting ${previous?.hash} in the same run."
        }
        recorded = ready
    }

    fun hash(): String = ready().hash

    /** The latest `FIXTURE_READY` line. */
    fun ready(): FixtureReady = checkNotNull(recorded) { "No restore has reported a Fixture hash yet." }
}
