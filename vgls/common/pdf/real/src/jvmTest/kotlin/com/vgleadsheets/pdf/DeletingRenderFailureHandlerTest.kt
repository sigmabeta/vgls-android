package com.vgleadsheets.pdf

import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeletingRenderFailureHandlerTest {
    private val fileSystem = FakeFileSystem()
    private val handler = DeletingRenderFailureHandler(fileSystem)

    @Test
    fun aFileThatFailedToRenderIsDeletedSoTheNextRequestDownloadsItAgain() {
        val file = "/sheets/broken.pdf".toPath()
        fileSystem.createDirectories(file.parent!!)
        fileSystem.write(file) { writeUtf8("not a pdf") }

        handler.onRenderFailed(file, IllegalStateException("bad pdf"))

        assertFalse(fileSystem.exists(file))
    }

    @Test
    fun aFileThatIsAlreadyGoneIsNotAnError() {
        val file = "/sheets/gone.pdf".toPath()

        handler.onRenderFailed(file, IllegalStateException("bad pdf"))

        assertFalse(fileSystem.exists(file))
    }

    @Test
    fun otherFilesAreLeftAlone() {
        val broken = "/sheets/broken.pdf".toPath()
        val fine = "/sheets/fine.pdf".toPath()
        fileSystem.createDirectories(broken.parent!!)
        fileSystem.write(broken) { writeUtf8("x") }
        fileSystem.write(fine) { writeUtf8("y") }

        handler.onRenderFailed(broken, IllegalStateException("bad pdf"))

        assertTrue(fileSystem.exists(fine))
    }
}
