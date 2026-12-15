// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import kotlin.test.Test
import kotlin.test.assertEquals

/** 表の検索と並べ替え（Web の `data-table.tsx` の `processed`・`compareValues`・`sortRows`）。 */
class DataTableTest {
    private data class Row(val name: String, val seen: Long?)

    private val columns = listOf(
        DataTableColumn<Row>("name", "名前", value = { it.name }),
        DataTableColumn<Row>("seen", "最後の接続", value = { it.seen }),
    )

    private val rows = listOf(Row("item 10", 3), Row("Item 2", null), Row("mac-studio", 20), Row("item 1", 100))

    private fun names(query: String = "", sort: DataTableSort? = null) = processRows(rows, columns, query, sort).map { it.name }

    @Test
    fun 検索はどれかの列の値に大文字と小文字を区別せずに入っている行を残す() {
        assertEquals(listOf("item 10", "Item 2", "item 1"), names("item"))
        assertEquals(listOf("item 1"), names("100"))
    }

    @Test
    fun 文字は数字の並びを数として比べ_数は数として比べ_空の値は向きによらず最後() {
        assertEquals(listOf("item 1", "Item 2", "item 10", "mac-studio"), names(sort = DataTableSort("name", ascending = true)))
        assertEquals(listOf("item 10", "mac-studio", "item 1", "Item 2"), names(sort = DataTableSort("seen", ascending = true)))
        assertEquals(listOf("item 1", "mac-studio", "item 10", "Item 2"), names(sort = DataTableSort("seen", ascending = false)))
    }

    @Test
    fun 表の見出しを押すと_ほかの列から昇順_降順_既定の順と変わる() {
        assertEquals(DataTableSort("name", ascending = true), nextHeaderSort(DataTableSort("seen", ascending = false), "name"))
        assertEquals(DataTableSort("name", ascending = false), nextHeaderSort(DataTableSort("name", ascending = true), "name"))
        assertEquals(null, nextHeaderSort(DataTableSort("name", ascending = false), "name"))
        assertEquals(DataTableSort("name", ascending = true), nextHeaderSort(null, "name"))
    }
}
