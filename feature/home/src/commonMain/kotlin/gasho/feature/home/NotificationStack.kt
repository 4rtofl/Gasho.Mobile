// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.IconButton
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.breakAnywhere
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.semibold
import gasho.core.designsystem.webSpring
import kotlinx.coroutines.launch

/** 重ねて見せる通知の数（Web の `maxVisible`）。 */
private const val MAX_VISIBLE = 3

/** 重ねたときに、後ろのカードをずらす高さ（12dp）と、縮める割合（4%）。 */
private const val STACK_OFFSET = 12f
private const val STACK_SCALE = 0.04f

/** 広げたときのカードの間（`marginBottom: 8`）。 */
private const val LIST_GAP = 8f

/** 右へこれより多く払うと既読にする（Web の `info.offset.x > 60`）。払える幅は 100dp、越えた分は半分だけ動く。 */
private const val DISMISS_AT = 60f
private const val DRAG_MAX = 100f

/** カードが出入りするときの値（Web の `initial` と `exit`）。 */
private const val ENTER_Y = -20f
private const val ENTER_SCALE = 0.95f
private const val EXIT_X = 80f
private const val EXIT_SCALE = 0.9f

/** 通知のカードの動き（Web の `motionTransitions.springResponsive`: stiffness 320、damping 24、mass 0.7）。 */
private val Responsive = webSpring<Float>(stiffness = 320f, damping = 24f, mass = 0.7f)

/** 出ているカード。今の通知に無ければ、消える動きのあいだだけ残している（Web の `AnimatePresence` の `popLayout`）。 */
private class Shown(var card: NotificationCard, entering: Boolean) {
    val y = Animatable(if (entering) ENTER_Y else Float.NaN)
    val scale = Animatable(if (entering) ENTER_SCALE else 1f)
    val alpha = Animatable(if (entering) 0f else 1f)
    val x = Animatable(0f)
}

/**
 * 通知の束（Web の `components/ui/notification-stack.tsx` の `NotificationStack`）。見出しの行に「通知（N）」と、2 件からは
 * 「すべて表示」「重ねる」を置く。重ねているときは前の 3 件を、後ろほど 12dp 下にずらして縮めて重ね、広げると縦に並べる。
 * カードを押すと [onSelect]、×か右へ 60dp より多く払うと [onDismiss]（既読にする）。消えたカードは右へ流れて消え、残りはばねで詰める。
 * 動きを減らす設定では、すぐに置く。
 */
@Composable
internal fun NotificationStack(
    items: List<NotificationCard>,
    onDismiss: (String) -> Unit,
    onSelect: (NotificationCard) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.s1),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.Bell, contentDescription = null, size = 14.dp, tint = GashoTheme.tailwind.neutral600)
                Text("通知（${items.size}）", style = GashoTheme.type.xs.medium, color = GashoTheme.tailwind.neutral400, maxLines = 1)
            }
            if (items.size > 1) {
                Text(
                    if (expanded) "重ねる" else "すべて表示",
                    modifier = Modifier.tappable { expanded = !expanded },
                    style = textOf(11.sp),
                    color = GashoTheme.tailwind.neutral500,
                    maxLines = 1,
                )
            }
        }
        if (items.isEmpty()) {
            Text(
                "新しい通知はありません",
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.xl))
                    .background(GashoTheme.colors.surface)
                    .cssBorder(GashoTheme.tailwind.neutral800, RoundedCornerShape(Radius.xl))
                    .padding(Space.s6),
                style = GashoTheme.type.xs,
                color = GashoTheme.tailwind.neutral500,
                textAlign = TextAlign.Center,
            )
        } else {
            Stack(items, expanded, onDismiss, onSelect)
        }
    }
}

@Composable
private fun Stack(items: List<NotificationCard>, expanded: Boolean, onDismiss: (String) -> Unit, onSelect: (NotificationCard) -> Unit) {
    val reduce = GashoTheme.reduceMotion
    val density = LocalDensity.current
    // 出しているカード（消える途中のものを含む）。消える動きが終わったら外し、[removed] を増やして描き直す。
    val live = remember { LinkedHashMap<String, Shown>() }
    var removed by remember { mutableIntStateOf(0) }
    val heights = remember { mutableStateMapOf<String, Int>() }
    val ids = items.mapTo(HashSet()) { it.id }
    val current = items.map { card -> live.getOrPut(card.id) { Shown(card, entering = !reduce) }.also { it.card = card } }
    // [removed] を読むので、カードを外すと描き直す。
    val leaving = if (removed >= 0) live.values.filter { it.card.id !in ids } else emptyList()

    val visible = if (expanded) current else current.take(MAX_VISIBLE)
    fun heightOf(s: Shown): Float = with(density) { (heights[s.card.id] ?: 0).toDp().value }
    // 広げたときは、上のカードの高さと間を足した所に置く。
    val listTops = HashMap<String, Float>()
    var bottom = 0f
    for (s in visible) {
        listTops[s.card.id] = bottom
        bottom += heightOf(s) + LIST_GAP
    }
    val height = if (expanded) bottom else 70f + minOf(items.size, MAX_VISIBLE) * STACK_OFFSET

    Box(Modifier.fillMaxWidth().height(height.dp)) {
        for (s in visible + leaving) {
            val exiting = s.card.id !in ids
            val index = visible.indexOf(s)
            key(s.card.id) {
                val targetY = if (expanded) listTops[s.card.id] ?: 0f else index * STACK_OFFSET
                val targetScale = if (expanded) 1f else 1f - index * STACK_SCALE
                Motion(s, exiting, targetY, targetScale, reduce) {
                    live.remove(s.card.id)
                    heights.remove(s.card.id)
                    removed++
                }
                Card(
                    s,
                    exiting = exiting,
                    onDismiss = { onDismiss(s.card.id) },
                    onSelect = { onSelect(s.card) },
                    modifier = Modifier
                        .zIndex(if (exiting) 0f else (items.size - index).toFloat())
                        .onSizeChanged { heights[s.card.id] = it.height }
                        .graphicsLayer {
                            translationY = (if (s.y.value.isNaN()) 0f else s.y.value).dp.toPx()
                            translationX = s.x.value.dp.toPx()
                            scaleX = s.scale.value
                            scaleY = s.scale.value
                            alpha = s.alpha.value
                        },
                )
            }
        }
    }
}

/** カードを今の場所へ動かす。出てきたカードは上から現れ、消えるカードは右へ流れて薄くなり、終わったら [onRemoved]。 */
@Composable
private fun Motion(s: Shown, exiting: Boolean, targetY: Float, targetScale: Float, reduce: Boolean, onRemoved: () -> Unit) {
    val spec: AnimationSpec<Float> = if (reduce) snap() else Responsive
    LaunchedEffect(exiting, targetY, targetScale) {
        if (exiting) {
            launch { s.x.animateTo(EXIT_X, spec) }
            launch { s.scale.animateTo(EXIT_SCALE, spec) }
            s.alpha.animateTo(0f, spec)
            onRemoved()
            return@LaunchedEffect
        }
        if (s.y.value.isNaN()) s.y.snapTo(targetY) else launch { s.y.animateTo(targetY, spec) }
        launch { s.x.animateTo(0f, spec) }
        launch { s.scale.animateTo(targetScale, spec) }
        launch { s.alpha.animateTo(1f, spec) }
    }
}

/**
 * 通知のカード（`rounded-xl border border-neutral-800 bg-surface p-3.5`）。左に種類の絵、題と時刻、その下に本文を 2 行まで、
 * 右に×（既読にする）。右へ払える。
 */
@Composable
private fun Card(s: Shown, exiting: Boolean, onDismiss: () -> Unit, onSelect: () -> Unit, modifier: Modifier) {
    val card = s.card
    val tw = GashoTheme.tailwind
    val reduce = GashoTheme.reduceMotion
    val scope = rememberCoroutineScope()
    var dragged by remember { mutableStateOf(0f) }
    val density = LocalDensity.current
    val shape = RoundedCornerShape(Radius.xl)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(GashoTheme.colors.surface)
            .cssBorder(tw.neutral800, shape)
            .draggable(
                state = rememberDraggableState { delta ->
                    if (exiting) return@rememberDraggableState
                    dragged += with(density) { delta.toDp().value }
                    // 0〜100dp の外は半分だけ動く（framer-motion の `dragElastic` 0.5）。
                    val x = when {
                        dragged < 0f -> dragged * 0.5f
                        dragged > DRAG_MAX -> DRAG_MAX + (dragged - DRAG_MAX) * 0.5f
                        else -> dragged
                    }
                    scope.launch { s.x.snapTo(x) }
                },
                orientation = Orientation.Horizontal,
                enabled = !exiting,
                onDragStarted = { dragged = s.x.value },
                onDragStopped = {
                    if (dragged > DISMISS_AT) {
                        onDismiss()
                    } else {
                        // 払い切らなければ元へ戻す（Web は放した所に残る。docs/screens.md の「Web と違うところ」）。
                        scope.launch { s.x.animateTo(0f, if (reduce) snap() else Responsive) }
                    }
                },
            )
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            Modifier
                .weight(1f)
                .tappable(onClick = onSelect)
                .semantics(mergeDescendants = true) { },
            horizontalArrangement = Arrangement.spacedBy(Space.s2_5),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.padding(top = Space.s0_5)) { TypeIcon(card.type) }
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        card.title,
                        modifier = Modifier.weight(1f, fill = false),
                        style = GashoTheme.type.xs.semibold,
                        color = tw.neutral50,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(card.time, style = textOf(10.sp), color = tw.neutral500, maxLines = 1)
                }
                if (card.description.isNotEmpty()) {
                    Text(
                        breakAnywhere(card.description),
                        modifier = Modifier.padding(top = Space.s0_5),
                        style = textOf(11.sp, lineHeight = 1.375f),
                        color = tw.neutral400,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        IconButton(icon = Lucide.X, label = "既読にする", onClick = onDismiss, tint = tw.neutral600, size = 18.dp, iconSize = 14.dp)
    }
}

/** 通知の種類の絵（16dp）: 終わったら白のチェック、確認が要れば黄の !、ほかは灰の i。 */
@Composable
private fun TypeIcon(type: NotificationType) {
    val tw = GashoTheme.tailwind
    when (type) {
        NotificationType.Success -> Icon(Lucide.CircleCheck, contentDescription = null, size = 16.dp, tint = tw.white)
        NotificationType.Warning -> Icon(Lucide.CircleExclamationPoint, contentDescription = null, size = 16.dp, tint = tw.amber400)
        NotificationType.Info -> Icon(Lucide.Info, contentDescription = null, size = 16.dp, tint = tw.neutral200)
    }
}
