// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

/**
 * 間隔と大きさ。CSS の 1px を 1dp にする（Web の iPhone での 393px と、アプリの 393dp が同じ幅になる）。
 * 名前は Tailwind の段（`p-4` → [s4] = 16dp）。
 */
object Space {
    val s0_5 = 2.dp
    val s1 = 4.dp
    val s1_5 = 6.dp
    val s2 = 8.dp
    val s2_5 = 10.dp
    val s3 = 12.dp
    val s3_5 = 14.dp
    val s4 = 16.dp
    val s5 = 20.dp
    val s6 = 24.dp
    val s8 = 32.dp
    val s10 = 40.dp
    val s12 = 48.dp
    val s16 = 64.dp
}

/** 角の丸み。`--radius`（0.625rem = 10dp）から作る段（plugin-sdk の `theme.css`）。 */
object Radius {
    val sm = 6.dp
    val md = 8.dp
    val lg = 10.dp
    val xl = 14.dp
    val xxl = 18.dp
    val xxxl = 22.dp
    val xxxxl = 26.dp
}

/** 決まった大きさ。 */
object Size {
    /** ボタン（`h-9`）。 */
    val button = 36.dp

    /** スマホの上のバー（`h-12`）。 */
    val topBar = 48.dp

    /** セッションのタブの行と下の欄（`h-9`）。 */
    val tabRow = 36.dp

    /** Tailwind の `sm:`（窓の幅 640px 以上）。 */
    val smMinWidth = 640.dp

    /** これより狭いとスマホの形にする（`lib/media.ts` の `(min-width: 768px)`）。 */
    val desktopMinWidth = 768.dp
}

/** 窓の幅と高さ（Web の `window.innerWidth`・`innerHeight`。Tailwind の `sm:`・`md:` が比べる幅）。 */
@Composable
fun windowSize(): DpSize = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.toSize().toDpSize() }

/** 窓の幅が [Size.desktopMinWidth] 以上か（Web の `useMediaQuery(DESKTOP)`。Tailwind の `md:`）。 */
@Composable
fun isDesktop(): Boolean = windowSize().width >= Size.desktopMinWidth

/** 窓の幅が 640dp 以上か（Tailwind の `sm:`）。 */
@Composable
fun atLeastSm(): Boolean = windowSize().width >= Size.smMinWidth

/** 親の余白の中で、左右へ [amount] ずつはみ出して広げる（Tailwind の `-mx-*`）。 */
fun Modifier.bleedX(amount: Dp): Modifier = layout { measurable, constraints ->
    val px = amount.roundToPx()
    val wide = if (constraints.hasBoundedWidth) constraints.maxWidth + 2 * px else constraints.maxWidth
    val placeable = measurable.measure(constraints.copy(minWidth = if (constraints.hasBoundedWidth) wide else constraints.minWidth, maxWidth = wide))
    layout((placeable.width - 2 * px).coerceAtLeast(0), placeable.height) { placeable.place(-px, 0) }
}

/**
 * 画面の本文（Web の `mx-auto max-w-* p-4 md:p-6`）。余白を含めて [maxWidth] まで広げて真ん中に寄せ、まわりを [padding]（既定は 16dp、
 * 幅の広い形では 24dp）空ける。スクロールする所の内側に付ける（スクロールは、寄せた外でもできる）。
 */
@Composable
fun Modifier.pageContent(maxWidth: Dp, padding: Dp = if (isDesktop()) Space.s6 else Space.s4): Modifier =
    wrapContentWidth().widthIn(max = maxWidth).fillMaxWidth().padding(padding)
