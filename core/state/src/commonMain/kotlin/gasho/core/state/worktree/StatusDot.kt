// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

// Web の `apps/web/src/components/status-badge.tsx` の `StatusDot` の、状態から見え方を決める所の写し（Gasho.Web 26464e6）。
// 色そのものは持たず、Tailwind の色の名前で返す。画面は `GashoTheme.tailwind` の同じ名前の色で描く。

/** 状態の点の色（Web の `DOT`）。Claude の番（作業中・確認待ち）は黄、終わったら緑、セッションが無ければ灰。 */
enum class DotColor {
    /** `amber-500`（作業中・確認待ち）。 */
    Amber500,

    /** `emerald-500`（待機中）。 */
    Emerald500,

    /** `neutral-500`（セッションの無い worktree）。 */
    Neutral500,

    /** `neutral-700`（オフラインなど、状態が分からない）。 */
    Neutral700,
}

/** 状態の点の見え方。 */
sealed interface StatusDotLook {
    /**
     * 点（10dp の丸）。[color] が null のとき（Web が色を決めていない、知らない状態）は塗らない。[ping] が true なら、同じ色の
     * 輪が広がって消える動き（Tailwind の `animate-ping`、不透明度 0.6）を重ねる。動きを減らす設定では止める。
     */
    data class Circle(val color: DotColor?, val ping: Boolean) : StatusDotLook

    /**
     * 点の代わりのベル（lucide の `Bell`、`amber-500`、14dp、線の太さ 2.5。10dp の点の場所に、上下左右に 2dp はみ出して置く）。
     * 出たときに 1 回揺れる（0.5 秒、easeInOut で 0・-12・10・-8・6・-2・0 度に回す。動きを減らす設定では揺らさない）。
     * 読み上げの名前は「読んでいない通知があります」（`core/designsystem` の `UnreadBell` が持つ）。
     */
    data object Bell : StatusDotLook
}

/** 状態の点の見え方。[unread] が true なら、状態にかかわらずベル（返事や質問を、まだ見ていない）。 */
fun statusDotLook(status: DotStatus, unread: Boolean = false): StatusDotLook {
    if (unread) return StatusDotLook.Bell
    val color = when (status) {
        DotStatus.Busy, DotStatus.Waiting -> DotColor.Amber500
        DotStatus.Idle -> DotColor.Emerald500
        DotStatus.None -> DotColor.Neutral500
        DotStatus.Unknown -> DotColor.Neutral700
        else -> null
    }
    return StatusDotLook.Circle(color, ping = status == DotStatus.Busy || status == DotStatus.Waiting)
}

/** [sessionDot]・[worktreeDot] の点の見え方。 */
fun statusDotLook(dot: Dot): StatusDotLook = statusDotLook(dot.status, dot.unread)
