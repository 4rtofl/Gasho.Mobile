// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import gasho.core.designsystem.ring
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** タイルの角（`rounded-2xl`）。 */
internal val TileShape = RoundedCornerShape(Radius.xxl)

/**
 * ホームのタイルの面（Web の `TILE`）: 地の色の角の丸い面。Web の `ring-1`（白の 7% の枠）は box-shadow で描かれ、同じ要素の
 * `style={{ boxShadow: TILE_SHADOW }}` に上書きされて出ないので、描かない。影（`TILE_SHADOW`）は暗い地ではほとんど見えないので描かない。
 */
@Composable
internal fun Modifier.tileSurface(): Modifier = background(GashoTheme.colors.background, TileShape)

/**
 * 文字の大きさを [size] にし、行の高さをその 1.5 倍にする（Tailwind の `text-[12.5px]` のような、行の高さを決めない文字。
 * 行の高さは、ページの既定の 1.5 倍を受け継ぐ）。
 */
@Composable
@ReadOnlyComposable
internal fun textOf(size: TextUnit, lineHeight: Float = 1.5f): TextStyle =
    GashoTheme.type.xs.copy(fontSize = size, lineHeight = size * lineHeight)

/**
 * 見出しのあるタイル（Web の `Tile`）: 余白 16dp の面に、13px の見出しと絵、その下に中身を置く。中身はタイルの残りの高さを使える。
 */
@Composable
internal fun Tile(title: String?, icon: ImageVector?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().tileSurface().padding(Space.s4)) {
        if (title != null) {
            Row(
                Modifier.padding(bottom = Space.s3).semantics(mergeDescendants = true) { heading() },
                horizontalArrangement = Arrangement.spacedBy(Space.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) Icon(icon, contentDescription = null, size = 16.dp, tint = GashoTheme.tailwind.neutral500)
                Text(title, style = textOf(13.sp).medium, color = GashoTheme.tailwind.neutral100, maxLines = 1)
            }
        }
        content()
    }
}

/**
 * 格子の 1 つの場所（Web の `BentoItem`）。タイルを置き、上の辺の真ん中に、動かすときにつかむつまみを描く（タッチの画面では
 * 常に出す。`h-6 w-12 rounded-b-lg pt-0.5`、GripHorizontal 16dp）。つまみを押して動かすと、タイルを並べ替える（[BentoGrid]）。
 * 読み上げでは「「名前」を移動」のボタンとして読み、前・後ろ・先頭・最後に移す操作を持つ。
 *
 * 動かしている間（[lifted]）は、影と白の 20% の枠を付け、置く場所に破線の枠を出す。
 */
@Composable
internal fun TileSortScope.BentoItem(tile: BentoTile, lifted: Boolean) {
    val white = GashoTheme.tailwind.white
    Box(
        if (lifted) {
            Modifier
                .shadow(24.dp, TileShape, clip = false, ambientColor = GashoTheme.tailwind.black, spotColor = GashoTheme.tailwind.black)
                .ring(white.copy(alpha = 0.2f), Radius.xxl)
        } else {
            Modifier
        },
    ) {
        if (lifted) {
            // 置く場所は、タイルが指について動いても、そこに残す。
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val o = liftOffset(tile.id)
                        translationX = -o.x
                        translationY = -o.y
                    }
                    .dashedBorder(white.copy(alpha = 0.2f), Radius.xxl),
            )
        }
        tile.content()
        val name = "「${tile.name}」を移動"
        val actions = moveActions(tile.id)
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .size(width = 48.dp, height = 24.dp)
                .dragHandle(tile.id)
                .clearAndSetSemantics {
                    contentDescription = name
                    role = Role.Button
                    customActions = actions
                }
                .padding(top = Space.s0_5),
            contentAlignment = Alignment.TopCenter,
        ) {
            Icon(Lucide.GripHorizontal, contentDescription = null, size = 16.dp, tint = GashoTheme.tailwind.neutral500)
        }
    }
}

/**
 * ホームのどこかに指が触れたことを、窓の中の位置で知らせる（Web の `useDismissOutside` が見る `pointerdown`）。
 * 線のグラフで選んだ点を、グラフの外に触れたら消すのに使う。
 */
internal class HomeTouches {
    private val flow = MutableSharedFlow<Offset>(extraBufferCapacity = 8)
    val downs: SharedFlow<Offset> get() = flow

    fun down(at: Offset) {
        flow.tryEmit(at)
    }
}

internal val LocalHomeTouches = staticCompositionLocalOf { HomeTouches() }

/** 中で指が触れるたびに [touches] に知らせる。中の部品の操作は止めない（最初の段で見るだけで、消費しない）。 */
@Composable
internal fun Modifier.reportTouches(touches: HomeTouches): Modifier {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    return onGloballyPositioned { coordinates = it }
        .pointerInput(touches) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                coordinates?.takeIf { it.isAttached }?.let { touches.down(it.localToWindow(down.position)) }
            }
        }
}
