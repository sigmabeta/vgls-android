package com.vgleadsheets.jvm

import net.sigmabeta.sage.atomicfiles.FileMover
import net.sigmabeta.sage.logging.Hatchet
import java.io.File
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes

/**
 * Moves the desktop data directory (databases with their SQLite `-wal`/`-shm` files, settings,
 * caches) from its old location to its new one, once. Call it before anything opens a file there.
 *
 * It runs only when the old directory exists and the new one doesn't. The old tree is copied into a
 * temporary sibling of the new directory, which is then renamed into place; the old directory is
 * deleted only after the rename succeeds. Any failure before that is logged, the temporary copy is
 * removed and the old directory stays in use, untouched, so the next launch tries again.
 *
 * Two launches at once are serialised by an OS file lock beside the new directory: the second waits,
 * then finds the new directory in place and uses it.
 *
 * @param files copies and deletes trees; a test fails it to simulate an interrupted copy.
 * @param mover renames the finished copy into place; a test fails it to simulate a failed rename.
 */
class DataDirMigration(
    private val hatchet: Hatchet,
    private val files: DataDirFiles = DataDirFiles.Default,
    private val mover: FileMover = FileMover.Default,
) {
    /** Migrates if needed and returns the directory to use: [new], or [old] if the move failed. */
    fun resolve(old: File, new: File): File = when {
        !needsMigration(old, new) -> new
        migrateUnderLock(old, new) -> new
        else -> old
    }

    private fun needsMigration(old: File, new: File) = old.exists() && !new.exists()

    /** True when [new] is in place afterwards, whether this launch or a concurrent one moved it. */
    private fun migrateUnderLock(old: File, new: File): Boolean {
        val parent = new.absoluteFile.parentFile.toPath()
        val lockFile = parent.resolve(".${new.name}.migration-lock")
        val moved = try {
            Files.createDirectories(parent)
            FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
                channel.lock().use {
                    // Another launch may have finished the move while this one waited for the lock.
                    !needsMigration(old, new) ||
                        migrate(old.toPath(), new.toPath(), parent.resolve(".${new.name}.migrating"))
                }
            }
        } catch (e: IOException) {
            hatchet.e("Couldn't lock $lockFile to move the data directory, keeping $old: $e")
            false
        }
        if (moved) deleteQuietly(lockFile)
        return moved
    }

    /** Returns true once [new] is in place; false (with [old] untouched) if the move failed. */
    private fun migrate(old: Path, new: Path, staging: Path): Boolean {
        try {
            // Under the lock, a staging copy can only be left over from a launch killed mid-copy.
            if (Files.exists(staging, LinkOption.NOFOLLOW_LINKS)) files.deleteTree(staging)
            files.copyTree(old, staging)
            mover.move(staging, new, emptyArray())
        } catch (e: IOException) {
            hatchet.e("Couldn't move the data directory from $old to $new, keeping the old one: $e")
            try {
                if (Files.exists(staging, LinkOption.NOFOLLOW_LINKS)) files.deleteTree(staging)
            } catch (cleanup: IOException) {
                hatchet.w("Couldn't remove the partial copy at $staging: $cleanup")
            }
            return false
        }
        hatchet.i("Moved the data directory from $old to $new")
        try {
            files.deleteTree(old)
        } catch (e: IOException) {
            // The new directory is complete and in use; a leftover old one is never read again.
            hatchet.w("Moved the data directory but couldn't delete the old one at $old: $e")
        }
        return true
    }

    private fun deleteQuietly(path: Path) {
        try {
            Files.deleteIfExists(path)
        } catch (@Suppress("SwallowedException") e: IOException) {
            // A leftover lock file is empty and harmless; the next migration check never needs it.
        }
    }
}

/** The tree operations [DataDirMigration] needs; the default uses [Files]. */
interface DataDirFiles {
    /** Copies [source] and everything under it to [target], which must not exist yet. */
    fun copyTree(source: Path, target: Path)

    /** Deletes [dir] and everything under it. */
    fun deleteTree(dir: Path)

    companion object {
        val Default: DataDirFiles = object : DataDirFiles {
            override fun copyTree(source: Path, target: Path) {
                Files.walkFileTree(
                    source,
                    object : SimpleFileVisitor<Path>() {
                        override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                            Files.copy(
                                dir,
                                target.resolve(source.relativize(dir).toString()),
                                StandardCopyOption.COPY_ATTRIBUTES,
                            )
                            return FileVisitResult.CONTINUE
                        }

                        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                            Files.copy(
                                file,
                                target.resolve(source.relativize(file).toString()),
                                StandardCopyOption.COPY_ATTRIBUTES,
                                LinkOption.NOFOLLOW_LINKS,
                            )
                            return FileVisitResult.CONTINUE
                        }
                    },
                )
            }

            override fun deleteTree(dir: Path) {
                Files.walkFileTree(
                    dir,
                    object : SimpleFileVisitor<Path>() {
                        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                            Files.delete(file)
                            return FileVisitResult.CONTINUE
                        }

                        override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult {
                            if (exc != null) throw exc
                            Files.delete(dir)
                            return FileVisitResult.CONTINUE
                        }
                    },
                )
            }
        }
    }
}
