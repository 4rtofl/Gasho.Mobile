// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.plugins

import gasho.core.protocol.CatalogPlugin
import gasho.core.protocol.PluginGenre
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PluginsUiStateTest {
    private fun listed(id: String, genre: String?) = CatalogPlugin(
        id = id,
        name = id,
        version = "1.0.0",
        genre = genre,
        api = "1.0",
        daemon = false,
        release = "$id-v1.0.0",
        file = "$id-1.0.0.tgz",
        sha256 = "",
        size = 1,
    )

    @Test
    fun カタログのジャンルの順に分け_載っていないジャンルは最後にまとめる() {
        val plugins = listOf(listed("a", "view"), listed("b", "other"), listed("c", "workflow"), listed("d", null), listed("e", "view"))
        val genres = listOf(PluginGenre("workflow", "進め方"), PluginGenre("empty", "空"), PluginGenre("view", "表示"))
        val groups = byGenre(plugins, genres)!!
        assertEquals(listOf("workflow", "view", null), groups.map { it.genre?.id })
        assertEquals(listOf(listOf("c"), listOf("a", "e"), listOf("b", "d")), groups.map { g -> g.plugins.map { it.id } })
        assertNull(byGenre(plugins, emptyList()))
    }
}
