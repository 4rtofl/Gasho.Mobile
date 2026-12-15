// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** 描くときの色。`Icon` が文字の色に塗り替える。 */
private val Ink = SolidColor(Color.Black)

/** lucide の絵を作る（24×24 の中に、太さ [strokeWidth]（lucide の既定は 2）の線で、端と角を丸く描く）。 */
internal fun lucide(name: String, strokeWidth: Float = 2f, draw: LucideBuilder.() -> Unit): ImageVector {
    val builder = ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    LucideBuilder(builder, strokeWidth).draw()
    return builder.build()
}

internal class LucideBuilder(private val builder: ImageVector.Builder, private val strokeWidth: Float) {
    /** SVG の path の文字 [d] を線で描く。[filled] なら中も塗る（lucide の `fill="currentColor"`）。 */
    fun path(d: String, filled: Boolean = false) {
        builder.addPath(
            pathData = addPathNodes(d),
            fill = if (filled) Ink else null,
            stroke = Ink,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
}
