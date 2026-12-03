package com.vgleadsheets.pdf

import net.sigmabeta.sage.pdf.PdfRenderFailureHandler
import okio.FileSystem
import okio.Path

/**
 * A PDF that fails to render is probably a corrupt download, so delete it: the next request for the
 * Sheet then downloads it again instead of failing on the same file forever.
 */
class DeletingRenderFailureHandler(
    private val fileSystem: FileSystem,
) : PdfRenderFailureHandler {
    override fun onRenderFailed(file: Path, cause: Throwable) {
        fileSystem.delete(file, mustExist = false)
    }
}
