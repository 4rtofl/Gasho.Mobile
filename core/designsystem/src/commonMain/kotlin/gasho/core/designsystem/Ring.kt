package gasho.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 面の外側に描く枠（Tailwind の `ring-1`。CSS の、広がりだけでぼかさない box-shadow）。面の外の幅 [width] に描き、
 * 角の丸みは面の丸み [radius] に [width] を足したものになる。面の大きさと位置は変えない。
 * 面を切り抜く `clip` より前に付ける（後に付けると、外側の枠が切られる）。
 */
fun Modifier.ring(color: Color, radius: Dp, width: Dp = 1.dp): Modifier = drawBehind {
    val w = width.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(-w / 2, -w / 2),
        size = Size(size.width + w, size.height + w),
        cornerRadius = CornerRadius(radius.toPx() + w / 2),
        style = Stroke(w),
    )
}
