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

/**
 * AetherLite 3.0.3 — keeps a small rolling backup of the worlds.
 *
 * A world that the game was writing when Android killed the process can lose `level.dat`
 * or region data; from the player's side the world is simply gone. The launcher cannot
 * stop the kill, but it can keep a copy from before the launch:
 *
 *  - at most one archive per [MIN_INTERVAL_MS] (a launch loop must not fill the disk),
 *  - only when `saves` actually contains a world,
 *  - skipped above [MAX_BYTES] so a huge world does not delay every launch,
 *  - the newest [MAX_BACKUPS] archives are kept, older ones are removed.
 *
 * The check and the zip are plain JVM code so they can be unit-tested.
 */
object WorldBackupScheduler {

    const val MAX_BACKUPS = 3
    const val MIN_INTERVAL_MS = 6 * 60 * 60 * 1000L
    const val MAX_BYTES = 1_500_000_000L

    /** True when a backup is due for [savesDir] at [now]. */
    fun shouldBackup(savesDir: File, now: Long = System.currentTimeMillis()): Boolean {
        if (!savesDir.isDirectory) return false
        if (WorldArchive.worldNames(savesDir).isEmpty()) return false
        if (sizeOf(savesDir) > MAX_BYTES) return false
        val newest = newestArchiveAt(savesDir)
        return newest == 0L || now - newest >= MIN_INTERVAL_MS
    }

    /**
     * Creates a backup when one is due and prunes old ones.
     *
     * @return the new archive, or `null` when nothing was written
     * @throws Exception when the zip itself fails; callers must not let that stop a launch
     */
    fun backupIfDue(savesDir: File, now: Long = System.currentTimeMillis()): File? {
        if (!shouldBackup(savesDir, now)) return null
        val archive = WorldArchive.backupAll(savesDir, WorldArchive.defaultBackupFile(savesDir, now))
        WorldArchive.prune(savesDir, MAX_BACKUPS)
        return archive
    }

    /** Newest `worlds-*.zip` time, or `0` when there is none. */
    fun newestArchiveAt(savesDir: File): Long =
        WorldArchive.backupDir(savesDir).listFiles()
            ?.filter { it.isFile && it.name.startsWith("worlds-") && it.name.endsWith(".zip", true) }
            ?.maxOfOrNull { WorldArchive.archiveTime(it) }
            ?: 0L

    private fun sizeOf(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}
