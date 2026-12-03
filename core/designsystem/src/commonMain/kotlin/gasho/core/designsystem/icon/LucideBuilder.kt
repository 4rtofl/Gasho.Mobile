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

/** lucide の絵を作る（24×24 の中に、太さ 2 の線で、端と角を丸く描く。lucide の既定）。 */
internal fun lucide(name: String, draw: LucideBuilder.() -> Unit): ImageVector {
    val builder = ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    LucideBuilder(builder).draw()
    return builder.build()
}

internal class LucideBuilder(private val builder: ImageVector.Builder) {
    /** SVG の path の文字 [d] を線で描く。[filled] なら中も塗る（lucide の `fill="currentColor"`）。 */
    fun path(d: String, filled: Boolean = false) {
        builder.addPath(
            pathData = addPathNodes(d),
            fill = if (filled) Ink else null,
            stroke = Ink,
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
}
