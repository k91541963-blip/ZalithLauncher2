/*
 * AetherLite Launcher
 * Fork of Zalith Launcher 2, original Copyright (C) 2025-2026 MovTery and contributors.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.game.world

import java.io.File

/** A world folder that was removed from `saves` but is still on disk. */
data class TrashedWorld(
    /** Folder inside the trash. */
    val dir: File,
    /** Original folder name, used when restoring. */
    val name: String,
    val deletedAt: Long
)

/**
 * AetherLite 3.0.3 — soft delete for worlds.
 *
 * Deleting a world used to be `FileUtils.deleteQuietly(saves/<name>)`, which is
 * unrecoverable. The folder is now moved to `<gameDir>/backups/deleted/`, so a mistaken
 * tap can be undone from the same screen. Nothing is ever overwritten: a restore refuses
 * to replace an existing world, and the world is only removed from `saves` after the move
 * succeeded.
 */
object WorldTrash {

    const val FOLDER = "deleted"
    private const val META_FILE = ".aether-trash"

    /** `<gameDir>/backups/deleted`. Same file system as `saves`, so the move is a rename. */
    fun rootFor(gameDir: File): File =
        File(File(gameDir, WorldArchive.BACKUP_DIR), FOLDER)

    /**
     * Moves [worldDir] into the trash.
     *
     * @return the new folder, or `null` when the move failed (the original is then kept)
     */
    fun move(worldDir: File, gameDir: File, now: Long = System.currentTimeMillis()): File? {
        if (!worldDir.isDirectory) return null
        val root = rootFor(gameDir).apply { if (!isDirectory) mkdirs() }
        if (!root.isDirectory) return null

        var target = File(root, "${worldDir.name}-$now")
        var suffix = 1
        while (target.exists()) {
            target = File(root, "${worldDir.name}-$now-${suffix++}")
        }

        // A rename keeps the world intact if anything below fails; a copy would double the
        // disk usage and can be interrupted half way.
        if (!worldDir.renameTo(target)) return null

        runCatching {
            File(target, META_FILE).writeText("${worldDir.name}\n$now")
        }
        return target
    }

    /** Trashed worlds, newest first. */
    fun list(gameDir: File): List<TrashedWorld> =
        rootFor(gameDir).listFiles()
            ?.filter { it.isDirectory }
            ?.map { dir ->
                val meta = runCatching { File(dir, META_FILE).readLines() }.getOrNull()
                val name = meta?.getOrNull(0)?.takeIf { it.isNotBlank() }
                    ?: dir.name.substringBeforeLast('-')
                val at = meta?.getOrNull(1)?.toLongOrNull()
                    ?: dir.lastModified()
                TrashedWorld(dir = dir, name = name, deletedAt = at)
            }
            ?.sortedByDescending { it.deletedAt }
            ?: emptyList()

    /**
     * Moves a trashed world back into [savesDir].
     *
     * @return false when a world with the same name already exists or the move failed
     */
    fun restore(item: TrashedWorld, savesDir: File): Boolean {
        if (!item.dir.isDirectory) return false
        if (!savesDir.isDirectory && !savesDir.mkdirs()) return false
        val target = File(savesDir, item.name)
        if (target.exists()) return false
        if (!item.dir.renameTo(target)) return false
        runCatching { File(target, META_FILE).delete() }
        return true
    }
}
