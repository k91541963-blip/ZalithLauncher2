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

import com.movtery.zalithlauncher.game.launch.QuickPlaySupport
import com.movtery.zalithlauncher.game.version.installed.VersionInfo
import com.movtery.zalithlauncher.utils.network.ServerAddress
import com.movtery.zalithlauncher.utils.network.quickPlayForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickPlaySupportTest {

    private fun info(
        minecraftVersion: String,
        singleplayer: Boolean = false,
        multiplayer: Boolean = false
    ) = VersionInfo(
        minecraftVersion = minecraftVersion,
        quickPlay = VersionInfo.QuickPlay(
            hasQuickPlaysSupport = singleplayer || multiplayer,
            isQuickPlaySingleplayer = singleplayer,
            isQuickPlayMultiplayer = multiplayer
        ),
        loaderInfos = emptyList()
    )

    @Test
    fun `fabric style json without rules still supports quick play from 1_20`() {
        // Fabric's own json has no `is_quick_play_*` rules; they live in the inherited
        // vanilla json. The old code therefore disabled the world button.
        val fabric = info("1.21.1")

        assertTrue(QuickPlaySupport.canQuickPlaySingleplayer(fabric))
        assertTrue(QuickPlaySupport.canQuickPlayMultiplayer(fabric))
    }

    @Test
    fun `new version numbering also supports quick play`() {
        assertTrue(QuickPlaySupport.supportsQuickPlay("26.2"))
        assertTrue(QuickPlaySupport.supportsQuickPlay("1.20"))
        assertTrue(QuickPlaySupport.supportsQuickPlay("1.20-pre1"))
        assertFalse(QuickPlaySupport.supportsQuickPlay("1.19.4"))
        assertFalse(QuickPlaySupport.supportsQuickPlay("1.9"))
    }

    @Test
    fun `older versions keep the server and port arguments`() {
        val old = info("1.19.4")

        assertFalse(QuickPlaySupport.canQuickPlaySingleplayer(old))
        assertFalse(QuickPlaySupport.canQuickPlayMultiplayer(old))
        assertFalse(QuickPlaySupport.supportsQuickPlay("1.19.4"))
    }

    @Test
    fun `an explicit json rule still enables quick play when the version cannot be compared`() {
        val snapshot = info("24w14a", singleplayer = true, multiplayer = true)

        assertTrue(QuickPlaySupport.canQuickPlaySingleplayer(snapshot))
        assertTrue(QuickPlaySupport.canQuickPlayMultiplayer(snapshot))
    }

    @Test
    fun `an unknown version without a rule does not claim support`() {
        assertFalse(QuickPlaySupport.supportsQuickPlay(""))
        assertFalse(QuickPlaySupport.canQuickPlaySingleplayer(null))
        assertFalse(QuickPlaySupport.canQuickPlayMultiplayer(null))
    }

    @Test
    fun `server addresses are trimmed and ipv6 is bracketed`() {
        assertEquals("mc.example.com", ServerAddress.parse("  mc.example.com  ").host)
        assertEquals(25566, ServerAddress.parse("mc.example.com:25566").port)

        // A bare IPv6 literal has several colons; splitting on the first one produced
        // host "2001" and a failed connection.
        val bare = ServerAddress.parse("2001:db8::1")
        assertEquals("2001:db8::1", bare.host)
        assertEquals(ServerAddress.DEFAULT_PORT, bare.port)

        val bracketed = ServerAddress.parse("[2001:db8::1]:25566")
        assertEquals("2001:db8::1", bracketed.host)
        assertEquals(25566, bracketed.port)

        assertEquals("mc.example.com:25565", ServerAddress.parse("mc.example.com").quickPlayForm())
        assertEquals("[2001:db8::1]:25566", bracketed.quickPlayForm())
    }
}
