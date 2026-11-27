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

package com.movtery.zalithlauncher.game.performance

import com.movtery.zalithlauncher.game.world.WorldArchive
import com.movtery.zalithlauncher.game.world.WorldBackupScheduler
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldBackupSchedulerTest {

    private fun saves(): File = File(Files.createTempDirectory("game").toFile(), "saves").apply { mkdirs() }

    private fun world(saves: File, name: String) {
        File(saves, name).apply { mkdirs() }
        File(saves, "$name/level.dat").writeText("level-$name")
    }

    @Test
    fun `nothing is backed up when there is no world`() {
        val saves = saves()

        assertFalse(WorldBackupScheduler.shouldBackup(saves, now = 10 * WorldBackupScheduler.MIN_INTERVAL_MS))
        assertNull(WorldBackupScheduler.backupIfDue(saves, now = 1_000L))
    }

    @Test
    fun `the first launch creates a backup and a second one is rate limited`() {
        val saves = saves()
        world(saves, "alpha")

        val archive = WorldBackupScheduler.backupIfDue(saves, now = 1_000L)
        assertNotNull(archive)
        assertTrue(archive!!.isFile)

        // Same timestamp: nothing to do.
        assertFalse(WorldBackupScheduler.shouldBackup(saves, now = 1_000L))
        assertNull(WorldBackupScheduler.backupIfDue(saves, now = 1_000L))

        // One millisecond before the interval: still nothing.
        assertFalse(
            WorldBackupScheduler.shouldBackup(
                saves,
                now = 1_000L + WorldBackupScheduler.MIN_INTERVAL_MS - 1
            )
        )

        assertTrue(
            WorldBackupScheduler.shouldBackup(
                saves,
                now = 1_000L + WorldBackupScheduler.MIN_INTERVAL_MS
            )
        )
    }

    @Test
    fun `only the newest backups are kept and foreign archives are untouched`() {
        val saves = saves()
        world(saves, "alpha")
        val backups = WorldArchive.backupDir(saves).apply { mkdirs() }

        (1L..5L).forEach { index ->
            File(backups, "worlds-$index.zip").writeText("x")
        }
        val foreign = File(backups, "my-own-world.zip").apply { writeText("x") }

        val deleted = WorldArchive.prune(saves, keep = 3)

        assertEquals(2, deleted.size)
        assertEquals(
            listOf("worlds-3.zip", "worlds-4.zip", "worlds-5.zip"),
            backups.listFiles()!!
                .map { it.name }
                .filter { it.startsWith("worlds-") }
                .sorted()
        )
        assertTrue(foreign.exists())
    }

    @Test
    fun `a huge saves folder is skipped so a launch is not delayed`() {
        val saves = saves()
        world(saves, "alpha")
        val big = File(saves, "alpha/region.mca")
        RandomAccessFile(big, "rw").use { it.setLength(WorldBackupScheduler.MAX_BYTES + 1) }

        assertFalse(WorldBackupScheduler.shouldBackup(saves, now = 1_000L))
    }
}
