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

import com.movtery.zalithlauncher.game.world.WorldTrash
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldTrashTest {

    private fun gameDir(): File = Files.createTempDirectory("game").toFile()

    private fun world(saves: File, name: String, content: String = "level-$name"): File =
        File(saves, name).apply {
            mkdirs()
            File(this, "level.dat").writeText(content)
        }

    @Test
    fun `delete moves the world instead of destroying it`() {
        val game = gameDir()
        val saves = File(game, "saves").apply { mkdirs() }
        val alpha = world(saves, "alpha")

        val moved = WorldTrash.move(alpha, game, now = 1_700_000_000_000L)

        assertTrue(moved != null)
        assertFalse(alpha.exists())
        assertEquals(1, WorldTrash.list(game).size)
        assertEquals("alpha", WorldTrash.list(game).first().name)
        assertEquals(
            "level-alpha",
            File(game, "backups/deleted/alpha-1700000000000/level.dat").readText()
        )
    }

    @Test
    fun `restore puts the world back under its original name`() {
        val game = gameDir()
        val saves = File(game, "saves").apply { mkdirs() }
        val alpha = world(saves, "alpha")
        WorldTrash.move(alpha, game, now = 1L)

        val item = WorldTrash.list(game).first()
        assertTrue(WorldTrash.restore(item, saves))

        assertTrue(File(saves, "alpha/level.dat").isFile)
        assertEquals("level-alpha", File(saves, "alpha/level.dat").readText())
        assertTrue(WorldTrash.list(game).isEmpty())
    }

    @Test
    fun `restore never overwrites a world that exists again`() {
        val game = gameDir()
        val saves = File(game, "saves").apply { mkdirs() }
        val alpha = world(saves, "alpha", "old")
        WorldTrash.move(alpha, game, now = 1L)
        world(saves, "alpha", "new")

        val item = WorldTrash.list(game).first()
        assertFalse(WorldTrash.restore(item, saves))
        assertEquals("new", File(saves, "alpha/level.dat").readText())
    }

    @Test
    fun `two deletes at the same millisecond do not collide`() {
        val game = gameDir()
        val saves = File(game, "saves").apply { mkdirs() }

        val first = WorldTrash.move(world(saves, "alpha"), game, now = 5L)
        assertNotNull(first)
        assertEquals("alpha-5", first!!.name)

        // A second world with the same name removed in the same millisecond.
        val second = WorldTrash.move(world(saves, "alpha"), game, now = 5L)
        assertNotNull(second)
        assertNotEquals(first.name, second!!.name)
        assertEquals(2, WorldTrash.list(game).size)
    }

    @Test
    fun `a missing world is not reported as moved`() {
        val game = gameDir()
        assertNull(WorldTrash.move(File(game, "saves/nope"), game))
    }
}
