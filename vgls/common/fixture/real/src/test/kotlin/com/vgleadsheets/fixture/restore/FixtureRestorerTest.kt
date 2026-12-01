package com.vgleadsheets.fixture.restore

import com.vgleadsheets.fixture.FixtureConstants
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException

class FixtureRestorerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val manifest = """
        {
          "fixtureHash": "1a2290ff",
          "seed": 24301,
          "clockMs": 1773576000000,
          "catalogSchemaVersion": 19,
          "userContentSchemaVersion": 4,
          "games": 626
        }
    """.trimIndent()

    private val assets = mutableMapOf(
        FixtureConstants.MANIFEST_NAME to manifest.toByteArray(),
        FixtureConstants.CATALOG_DATABASE_NAME to byteArrayOf(1, 2, 3),
        FixtureConstants.USER_CONTENT_DATABASE_NAME to byteArrayOf(4, 5, 6),
    )

    private fun restorer(dir: File) = FixtureRestorer(
        readAsset = { name -> ByteArrayInputStream(assets[name] ?: throw FileNotFoundException(name)) },
        databaseDirectory = dir,
    )

    @Test
    fun restoresBothDatabasesIntoAMissingDirectory() {
        val dir = File(folder.root, "databases")

        val info = restorer(dir).restore()

        assertArrayEquals(byteArrayOf(1, 2, 3), File(dir, "vgls-database").readBytes())
        assertArrayEquals(byteArrayOf(4, 5, 6), File(dir, "user-content-database").readBytes())
        assertEquals(FixtureManifestInfo("1a2290ff", 1_773_576_000_000L, 19, 4), info)
    }

    @Test
    fun replacesExistingFilesAndDropsTheirJournals() {
        val dir = folder.newFolder("databases")
        listOf("vgls-database", "vgls-database-wal", "vgls-database-shm", "vgls-database-journal")
            .forEach { File(dir, it).writeText("old") }

        restorer(dir).restore()

        assertArrayEquals(byteArrayOf(1, 2, 3), File(dir, "vgls-database").readBytes())
        assertFalse(File(dir, "vgls-database-wal").exists())
        assertFalse(File(dir, "vgls-database-shm").exists())
        assertFalse(File(dir, "vgls-database-journal").exists())
    }

    @Test
    fun leavesNoTemporaryFilesBehind() {
        val dir = folder.newFolder("databases")

        restorer(dir).restore()

        assertEquals(setOf("vgls-database", "user-content-database"), dir.list()!!.toSet())
    }

    @Test
    fun canRestoreOnlyUserContent() {
        val dir = folder.newFolder("databases")
        File(dir, "vgls-database").writeText("keep")
        File(dir, "user-content-database").writeText("old")

        restorer(dir).restore(setOf(FixtureDatabase.USER_CONTENT))

        assertEquals("keep", File(dir, "vgls-database").readText())
        assertArrayEquals(byteArrayOf(4, 5, 6), File(dir, "user-content-database").readBytes())
    }

    @Test
    fun aMissingAssetLeavesEverythingAsItWas() {
        val dir = folder.newFolder("databases")
        File(dir, "vgls-database").writeText("old catalog")
        File(dir, "user-content-database").writeText("old user content")
        assets.remove(FixtureConstants.USER_CONTENT_DATABASE_NAME)

        try {
            restorer(dir).restore()
            fail("expected a restore failure")
        } catch (expected: FixtureRestoreException) {
            assertTrue(expected.message!!.contains("user-content-database"))
        }

        assertEquals("old catalog", File(dir, "vgls-database").readText())
        assertEquals("old user content", File(dir, "user-content-database").readText())
        assertEquals(setOf("vgls-database", "user-content-database"), dir.list()!!.toSet())
    }

    @Test
    fun aManifestWithoutAHashIsRejected() {
        assets[FixtureConstants.MANIFEST_NAME] = "{ \"seed\": 1 }".toByteArray()

        try {
            restorer(folder.newFolder("databases")).restore()
            fail("expected a restore failure")
        } catch (expected: FixtureRestoreException) {
            assertTrue(expected.message!!.contains("fixtureHash"))
        }
    }
}
