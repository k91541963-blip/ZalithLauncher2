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

package com.movtery.zalithlauncher.game.launch

import com.movtery.zalithlauncher.game.version.installed.VersionInfo

/**
 * AetherLite 3.0.3 — decides how to ask Minecraft to open a world or join a server.
 *
 * The upstream check only looked at the feature rules of the **top-level** version JSON.
 * Fabric, Quilt, Forge and NeoForge instances keep those rules in the inherited vanilla
 * JSON, so their own JSON has no `is_quick_play_*` entry and the launcher concluded
 * "quick play is unsupported":
 *
 *  - the world screen disabled the quick-play action, so tapping a world did not start it,
 *  - server joins fell back to `--server`/`--port`, which Minecraft 1.20 removed, so the
 *    game started but never connected.
 *
 * Quick Play was added in 1.20. For every release at or above it the arguments are valid
 * regardless of where the feature rules happen to live, so the version number is the
 * authoritative signal. The JSON rule is still honoured as a fallback for snapshots and
 * forks whose version string cannot be compared.
 */
object QuickPlaySupport {

    /** First release with `--quickPlaySingleplayer` / `--quickPlayMultiplayer`. */
    const val FIRST_RELEASE = "1.20"

    private val RELEASE = Regex("""^(\d+)\.(\d+)""")

    /**
     * True when [minecraftVersion] is a release that understands the quick-play args.
     *
     * The number is parsed here instead of going through `GameVersionNumber`, which loads
     * `/assets/game/versions.txt` from the APK and is therefore unavailable in plain JVM
     * unit tests. Snapshots such as `24w14a` are not releases and fall back to the JSON
     * rule, which is exactly what the launcher has to do anyway.
     */
    fun supportsQuickPlay(minecraftVersion: String): Boolean {
        val match = RELEASE.find(minecraftVersion.trim()) ?: return false
        val major = match.groupValues[1].toIntOrNull() ?: return false
        val minor = match.groupValues[2].toIntOrNull() ?: return false

        // 1.x is the old scheme, 26.x and later the new one. Both are >= 1.20 in practice.
        return if (major == 1) minor >= 20 else major > 1
    }

    /**
     * Whether `--quickPlaySingleplayer <worldFolder>` should be passed.
     *
     * @param info the selected instance; the inherited vanilla JSON is not needed because
     *   the Minecraft version alone is enough from 1.20 on.
     */
    fun canQuickPlaySingleplayer(info: VersionInfo?): Boolean =
        info?.quickPlay?.isQuickPlaySingleplayer == true ||
            supportsQuickPlay(info?.minecraftVersion.orEmpty())

    /** Whether `--quickPlayMultiplayer host:port` should be passed instead of `--server`. */
    fun canQuickPlayMultiplayer(info: VersionInfo?): Boolean =
        info?.quickPlay?.isQuickPlayMultiplayer == true ||
            supportsQuickPlay(info?.minecraftVersion.orEmpty())
}
