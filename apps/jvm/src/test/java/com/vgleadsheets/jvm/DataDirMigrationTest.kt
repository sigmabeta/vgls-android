package com.vgleadsheets.jvm

import net.sigmabeta.sage.atomicfiles.FileMover
import net.sigmabeta.sage.logging.Severity
import net.sigmabeta.sage.testing.RecordingHatchet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

class DataDirMigrationTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val hatchet = RecordingHatchet()

    private val old: File get() = File(temp.root, "home/.vgleadsheets")
    private val new: File get() = File(temp.root, "home/Library/Application Support/VGLeadSheets")

    @Test
    fun nothingToMigrateUsesTheNewDirectoryAndCreatesNothing() {
        val used = DataDirMigration(hatchet).resolve(old, new)

        assertEquals(new, used)
        assertFalse(old.exists())
        assertFalse(new.exists())
        assertEquals(emptyList<String>(), hatchet.errors)
    }

    @Test
    fun oldDirectoryMovesToTheNewLocationWithItsSqliteSideFiles() {
        writeOldData()

        val used = DataDirMigration(hatchet).resolve(old, new)

        assertEquals(new, used)
        assertEquals(OLD_DATA, contentsOf(new))
        assertFalse(old.exists())
        // No temporary copy or lock file is left beside it.
        assertEquals(listOf("VGLeadSheets"), new.parentFile.list()?.toList())
        assertEquals(emptyList<String>(), hatchet.errors)
    }

    @Test
    fun interruptedCopyKeepsTheOldDirectoryAndRemovesThePartialCopy() {
        writeOldData()
        val failingCopy = object : DataDirFiles by DataDirFiles.Default {
            override fun copyTree(source: Path, target: Path) {
                // Part of the tree lands before the disk fills up.
                Files.createDirectories(target)
                Files.copy(source.resolve("vgls-database"), target.resolve("vgls-database"))
                throw IOException("No space left on device")
            }
        }

        val used = DataDirMigration(hatchet, files = failingCopy).resolve(old, new)

        assertOldKeptAndNothingNew(used)
        assertTrue(hatchet.errors.single().contains("No space left on device"))
    }

    @Test
    fun failedRenameKeepsTheOldDirectoryAndRemovesTheCopy() {
        writeOldData()
        val failingRename = FileMover { _, _, _ -> throw IOException("Operation not permitted") }

        val used = DataDirMigration(hatchet, mover = failingRename).resolve(old, new)

        assertOldKeptAndNothingNew(used)
        assertTrue(hatchet.errors.single().contains("Operation not permitted"))
    }

    @Test
    fun whenBothExistTheNewOneWinsAndTheOldOneIsUntouched() {
        writeOldData()
        File(new, "settings.properties").apply { parentFile.mkdirs() }.writeText("theme=light")

        val used = DataDirMigration(hatchet).resolve(old, new)

        assertEquals(new, used)
        assertEquals(mapOf("settings.properties" to "theme=light"), contentsOf(new))
        assertEquals(OLD_DATA, contentsOf(old))
        assertEquals(emptyList<String>(), hatchet.errors)
    }

    @Test
    fun aCopyLeftByAKilledLaunchIsReplaced() {
        writeOldData()
        File(new.parentFile, ".VGLeadSheets.migrating/vgls-database").apply { parentFile.mkdirs() }.writeText("half")

        val used = DataDirMigration(hatchet).resolve(old, new)

        assertEquals(new, used)
        assertEquals(OLD_DATA, contentsOf(new))
        assertEquals(listOf("VGLeadSheets"), new.parentFile.list()?.toList())
    }

    @Test
    fun aLeftoverOldDirectoryAfterTheMoveStillUsesTheNewOne() {
        writeOldData()
        val failingDelete = object : DataDirFiles by DataDirFiles.Default {
            override fun deleteTree(dir: Path) {
                if (dir == old.toPath()) throw IOException("The process cannot access the file")
                DataDirFiles.Default.deleteTree(dir)
            }
        }

        val used = DataDirMigration(hatchet, files = failingDelete).resolve(old, new)

        assertEquals(new, used)
        assertEquals(OLD_DATA, contentsOf(new))
        assertTrue(hatchet.messagesAt(Severity.WARN).single().contains("The process cannot access the file"))
    }

    private fun assertOldKeptAndNothingNew(used: File) {
        assertEquals(old, used)
        assertEquals(OLD_DATA, contentsOf(old))
        assertFalse(new.exists())
        // The temporary copy is gone; at most the lock file stays.
        assertEquals(emptyList<String>(), new.parentFile.list()?.filterNot { it.endsWith(".migration-lock") })
    }

    private fun writeOldData() {
        OLD_DATA.forEach { (path, text) -> File(old, path).apply { parentFile.mkdirs() }.writeText(text) }
    }

    /** Every file under [dir], by path relative to it. */
    private fun contentsOf(dir: File): Map<String, String> = dir.walkTopDown()
        .filter { it.isFile }
        .associate { it.relativeTo(dir).invariantSeparatorsPath to it.readText() }

    private companion object {
        val OLD_DATA = mapOf(
            "vgls-database" to "catalog",
            "vgls-database-wal" to "catalog wal",
            "vgls-database-shm" to "catalog shm",
            "user-content-database" to "favourites",
            "user-content-database-wal" to "favourites wal",
            "user-content-database-shm" to "favourites shm",
            "settings.properties" to "theme=dark",
            "pdfs/sheet.pdf" to "pdf bytes",
            "image-cache/journal" to "cache journal",
        )
    }
}
