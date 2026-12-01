package com.vgleadsheets.fixture.reset

import androidx.room.PooledConnection
import androidx.room.RoomDatabase
import androidx.room.immediateTransaction
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.SQLITE_DATA_BLOB
import androidx.sqlite.SQLITE_DATA_FLOAT
import androidx.sqlite.SQLITE_DATA_INTEGER
import androidx.sqlite.SQLITE_DATA_TEXT
import androidx.sqlite.SQLiteStatement

/**
 * Rewrites the rows of a user-content database that is open and in use, so that they equal those of a pristine
 * database of the same schema (the Fixture's). The file is never replaced: replacing a database under a live
 * process is unsafe, while rewriting its rows through the open connection is just another write.
 *
 * The pristine rows are read through the pristine database's own connection into memory (they are small), so
 * nothing is attached to the live database. Every statement that touches the live database runs inside an
 * immediate transaction. That matters on Android, where Room's SupportSQLite mode hands out one wrapper over a
 * framework `SQLiteDatabase` whose own pool may run a plain read on another connection of a WAL database: inside a
 * transaction the framework session keeps every statement, reads included, on the transaction's (primary)
 * connection, and the write lock keeps other writers out for the whole of it.
 *
 * The writes fire Room's invalidation triggers, so every observing `Flow` re-queries.
 *
 * A write from a coroutine that was already running when the reset began (a play recorded just as the viewer
 * went away) can land between two transactions. [reset] therefore checks the result against the pristine rows
 * in a transaction of its own, and repeats until they match.
 */
class UserContentResetter(private val live: RoomDatabase) {
    /**
     * @property passes how many rewrites it took (1 unless a late write got in between)
     * @property changedTables the tables that differed from the pristine rows before the first rewrite
     */
    data class Result(val passes: Int, val changedTables: List<String>)

    /** Throws if the database never ended up equal to [pristine]. */
    suspend fun reset(pristine: RoomDatabase, maxPasses: Int = DEFAULT_MAX_PASSES): Result {
        val wanted = pristine.useReaderConnection { it.readAll() }

        return live.useWriterConnection { connection ->
            var changed = emptyList<String>()
            var passes = 0
            var differing: List<String>
            do {
                passes++
                // Comparing and rewriting in one transaction keeps what is reported identical to what was undone.
                val before = connection.immediateTransaction { diff(wanted).also { rewrite(wanted) } }
                if (passes == 1) changed = before
                differing = connection.immediateTransaction { diff(wanted) }
            } while (differing.isNotEmpty() && passes < maxPasses)
            check(differing.isEmpty()) {
                "User content still differs from the Fixture after $passes passes: $differing"
            }
            Result(passes, changed.filter { it != SEQUENCE_TABLE })
        }
    }

    private class Contents(val tables: Map<String, Table>, val sequences: List<List<Any?>>?)

    private class Table(val columns: List<String>, val rows: List<List<Any?>>)

    private suspend fun PooledConnection.readAll(): Contents {
        val tables = userTables().associateWith { name ->
            val columns = columnsOf(name)
            val select = "SELECT ${columns.joinToString(", ") { quote(it) }} FROM ${quote(name)}"
            Table(columns, readRows(select, columns.size))
        }
        return Contents(tables, readSequences())
    }

    /** The database's own tables: Room's bookkeeping and SQLite's internals are not user content. */
    private suspend fun PooledConnection.userTables(): List<String> = usePrepared(
        "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' " +
            "AND name NOT IN ('room_master_table', 'room_table_modification_log', 'android_metadata') ORDER BY name"
    ) { statement -> buildList { while (statement.step()) add(statement.getText(0)) } }

    private suspend fun PooledConnection.columnsOf(table: String, marker: String = ""): List<String> =
        usePrepared(marker + "PRAGMA table_info(${quote(table)})") { statement ->
            buildList { while (statement.step()) add(statement.getText(NAME_COLUMN)) }
        }

    private suspend fun PooledConnection.readRows(sql: String, width: Int): List<List<Any?>> = usePrepared(sql) { s ->
        buildList { while (s.step()) add(List(width) { s.read(it) }) }
    }

    /** AUTOINCREMENT counters live outside the tables; without them the next play gets a different id. */
    private suspend fun PooledConnection.readSequences(marker: String = ""): List<List<Any?>>? {
        val exists = usePrepared(marker + "SELECT count(*) FROM sqlite_master WHERE name = '$SEQUENCE_TABLE'") {
            it.step() && it.getLong(0) > 0
        }
        return if (exists) readRows(marker + "SELECT name, seq FROM $SEQUENCE_TABLE", 2) else null
    }

    /** Tables (and the sequence table) whose rows are not exactly the pristine ones. Run inside a transaction. */
    private suspend fun PooledConnection.diff(wanted: Contents): List<String> {
        val different = wanted.tables.filter { (name, table) ->
            val columns = columnsOf(name, MARKER)
            check(columns == table.columns) { "$name has columns $columns, the Fixture has ${table.columns}." }
            val select = "SELECT ${columns.joinToString(", ") { quote(it) }} FROM ${quote(name)}"
            val rows = readRows(MARKER + select, columns.size)
            rows.map(::key).sorted() != table.rows.map(::key).sorted()
        }.keys.toMutableList()
        if (wanted.sequences != null) {
            val sequences = readSequences(MARKER)?.map(::key)?.sorted()
            if (sequences != wanted.sequences.map(::key).sorted()) different += SEQUENCE_TABLE
        }
        return different
    }

    /** Empties and refills every table with bound values, so NULL/INTEGER/REAL/TEXT/BLOB survive exactly. */
    private suspend fun PooledConnection.rewrite(wanted: Contents) {
        wanted.tables.forEach { (name, table) ->
            usePrepared(MARKER + "DELETE FROM ${quote(name)}") { it.step() }
            insert(name, table.columns, table.rows)
        }
        if (wanted.sequences != null) {
            usePrepared(MARKER + "DELETE FROM $SEQUENCE_TABLE") { it.step() }
            insert(SEQUENCE_TABLE, listOf("name", "seq"), wanted.sequences)
        }
    }

    private suspend fun PooledConnection.insert(table: String, columns: List<String>, rows: List<List<Any?>>) {
        if (rows.isEmpty()) return
        val sql = MARKER + "INSERT INTO ${quote(table)} (${columns.joinToString(", ") { quote(it) }}) " +
            "VALUES (${columns.joinToString(", ") { "?" }})"
        usePrepared(sql) { statement ->
            rows.forEach { row ->
                row.forEachIndexed { index, value -> statement.bind(index + 1, value) }
                statement.step()
                statement.reset()
            }
        }
    }

    private fun SQLiteStatement.read(index: Int): Any? = when (getColumnType(index)) {
        SQLITE_DATA_INTEGER -> getLong(index)
        SQLITE_DATA_FLOAT -> getDouble(index)
        SQLITE_DATA_TEXT -> getText(index)
        SQLITE_DATA_BLOB -> getBlob(index)
        else -> null
    }

    private fun SQLiteStatement.bind(index: Int, value: Any?) = when (value) {
        null -> bindNull(index)
        is Long -> bindLong(index, value)
        is Double -> bindDouble(index, value)
        is String -> bindText(index, value)
        is ByteArray -> bindBlob(index, value)
        else -> error("Unexpected SQLite value ${value.javaClass}.")
    }

    /** A comparable form of a row that tells 1, 1.0, "1" and x'31' apart. */
    private fun key(row: List<Any?>): String = row.joinToString("\u0001") { value ->
        when (value) {
            null -> "N"
            is Long -> "I$value"
            is Double -> "R${value.toRawBits()}"
            is String -> "T$value"
            is ByteArray -> "B" + value.joinToString("") { "%02x".format(it) }
            else -> error("Unexpected SQLite value ${value.javaClass}.")
        }
    }

    private fun quote(identifier: String) = "\"${identifier.replace("\"", "\"\"")}\""

    companion object {
        /** Leads every statement this class runs against the live database, so a test can pick them out of a log. */
        const val MARKER = "/* user-content-reset */ "

        private const val SEQUENCE_TABLE = "sqlite_sequence"
        private const val DEFAULT_MAX_PASSES = 3
        private const val NAME_COLUMN = 1
    }
}
