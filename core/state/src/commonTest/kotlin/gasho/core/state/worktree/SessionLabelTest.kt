// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.SessionStatus
import kotlin.test.Test
import kotlin.test.assertEquals

/** Web の `apps/web/test/format.test.ts` の `sessionLabel` の分の写し。 */
class SessionLabelTest {
    private fun s(managed: Boolean? = null, name: String? = null, title: String? = null, cwd: String = "/src/app") =
        session("0123456789abcdef", cwd = cwd, status = SessionStatus.Waiting, managed = managed, name = name, title = title)

    @Test
    fun セッションは_Gasho_で付けた名前_題_名前_フォルダー_id_の先頭の順で名付ける() {
        assertEquals("review", sessionLabel(s(managed = true, name = "review", title = "Fix the bug")))
        assertEquals("Fix the bug", sessionLabel(s(name = "review", title = "Fix the bug")))
        assertEquals("review", sessionLabel(s(name = "review")))
        assertEquals("app", sessionLabel(s()))
        assertEquals("01234567", sessionLabel(s(cwd = "")))
    }

    @Test
    fun パスの最後の部分は後ろの_スラッシュ_を無視する() {
        assertEquals("app", basename("/src/app/"))
        assertEquals("app", basename("app"))
        assertEquals("/", basename("/"))
        assertEquals("", basename(""))
    }
}
