package gasho.app.frame

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Size
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.IconButton
import gasho.core.designsystem.component.LogoGlyph
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.semibold

/** 上のバーの真ん中に出すもの（Web の `App.tsx` の `<header>`）。 */
internal sealed interface TopBarTitle {
    /** 🙏 と「Gasho」（ホームなど）。 */
    data object Brand : TopBarTitle

    /** 開いているセッションの名前（`sessionLabel`）。 */
    data class Session(val label: String) : TopBarTitle

    /** パネル（ファイル・ブランチのグラフ）の見出し。パネルを作る回 10 で中身を足す。 */
    data object Panel : TopBarTitle
}

/**
 * スマホの上のバー（`h-12 border-b px-3 gap-2`）。左にドロワーを開くボタン、真ん中に [title]、
 * Gasho サーバーとの接続が切れているあいだは右に「再接続中…」（`text-xs text-red-400`）を出す。
 */
@Composable
internal fun TopBar(title: TopBarTitle, connected: Boolean, onOpenDrawer: () -> Unit, modifier: Modifier = Modifier) {
    val border = GashoTheme.colors.border
    Row(
        modifier
            .fillMaxWidth()
            .height(Size.topBar)
            .drawBehind {
                val y = size.height - 0.5.dp.toPx()
                drawLine(border, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            // 下の 1dp は縁の線（CSS の border は箱の内側に入る）。
            .padding(start = Space.s3, end = Space.s3, bottom = 1.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // SidebarTrigger: `size-9 rounded-lg text-neutral-400`、`PanelLeft` 18px。
        IconButton(
            icon = Lucide.PanelLeft,
            label = "サイドバーを開く",
            onClick = onOpenDrawer,
            tint = GashoTheme.tailwind.neutral400,
            size = 36.dp,
            iconSize = 18.dp,
        )
        when (title) {
            TopBarTitle.Brand -> Row(horizontalArrangement = Arrangement.spacedBy(Space.s1_5), verticalAlignment = Alignment.CenterVertically) {
                LogoGlyph(16.sp)
                Text("Gasho", style = GashoTheme.type.base.semibold)
            }
            is TopBarTitle.Session -> Text(
                title.label,
                style = GashoTheme.type.sm.semibold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).semantics { heading() },
            )
            TopBarTitle.Panel -> Box(Modifier.weight(1f))
        }
        if (!connected) {
            Box(Modifier.weight(1f))
            Text("再接続中…", style = GashoTheme.type.xs, color = GashoTheme.tailwind.red400, maxLines = 1)
        }
    }
}
