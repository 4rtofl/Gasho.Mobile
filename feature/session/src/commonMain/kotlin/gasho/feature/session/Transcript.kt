package gasho.feature.session

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.markdown.LocalChatScale
import gasho.core.designsystem.markdown.scaled
import gasho.core.designsystem.ring
import gasho.core.state.TranscriptState
import kotlinx.coroutines.launch

// Web の `components/transcript.tsx` の `Transcript` の写し（Gasho.Web de26cba）。

/** 読み込んだ所の上から、画面の高さのこの倍のうちに来たら、前の発言を頼む。 */
private const val PREFETCH_SCREENS = 2

/** 一番下からこれより近ければ、一番下にいるとする（新しい発言に付いていく）。 */
private val NEAR_BOTTOM = 120.dp

private const val TOP_ROW = "top"
private const val MESSAGE = "message"

/**
 * 会話。上へ戻ると、読み込んだ所の上が見える前に前の発言を頼み、来たら上に足す（見ている行は key で同じ所に残る）。
 * 一番下にいるあいだは、新しい発言と画面の高さの変化に付いていく。[source]: 画像を読むセッション（working server が
 * オフラインのあいだ、まだ読んでいない会話は、出せない理由を言う）。[onLoadOlder] は読み込んだ所の前のページを、[onRetry] は
 * 最新のページを頼む。[footer] は下に重ねるもの（入力欄、回 6）。
 */
@Composable
internal fun Transcript(
    state: TranscriptState?,
    source: MediaSource,
    onLoadOlder: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    footer: (@Composable () -> Unit)? = null,
) {
    val all = state?.entries.orEmpty()
    val start = state?.start ?: 0
    val loading = state?.loading == true
    // 発言を出したまま読めなかった: 前のページか、読み直した会話。
    val failed = state?.error != null && all.isNotEmpty()
    // 前の発言があるあいだ、発言の上の行: 読んでいる所か、読めなかった理由。
    val topRow = start > 0 || failed
    val results = remember(all) { ToolResults(all) }
    val items = remember(all, start, results) { transcriptItems(all, start, results::called) }
    val near = with(LocalDensity.current) { NEAR_BOTTOM.toPx() }
    val error = state?.error
    val errorRow = error != null && all.isEmpty()
    val message = when {
        state == null && !source.online -> "working server がオフラインなので、会話を読めません。つながったら読み込みます。"
        state == null || (state.loading && all.isEmpty()) -> "読み込み中…"
        all.isEmpty() && error == null -> "まだ会話がありません"
        else -> null
    }
    val shown = message == null && all.isNotEmpty()
    val lastIndex = (if (topRow) 1 else 0) + (if (errorRow) 1 else 0) + (if (message != null) 1 else items.size) - 1

    // 一番下にいるか。スクロールしたときだけ決め直す（発言が来ても、付いていく前に変えない）。
    var atBottom by remember { mutableStateOf(true) }
    val seen = remember { Seen() }
    if (shown && (seen.count == 0 || atBottom) && items.size != seen.count) {
        // 最初に読んだときと、一番下にいるあいだに発言が来たとき。描く前に頼むので、ちらつかない。最後の行を上に合わせると、
        // 一番下より先へは動かないので、一番下になる。
        listState.requestScrollToItem(lastIndex.coerceAtLeast(0))
    }
    seen.count = if (shown) items.size else 0
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }.collect {
            atBottom = distanceToEnd(listState) < near
        }
    }
    // 読み込んだ所の上に近づいたら、前のページを 1 つずつ頼む。短いページや速いスクロールでは、足りるまで続けて頼む。
    LaunchedEffect(listState, state?.start, loading, error, items.size) {
        snapshotFlow { distanceToTop(listState)?.let { it <= listState.layoutInfo.viewportSize.height * PREFETCH_SCREENS } }.collect { close ->
            if (close == true && state != null && state.start > 0 && !state.loading && state.error == null) onLoadOlder()
        }
    }

    val colors = GashoTheme.colors
    val muted = colors.mutedForeground
    val sm = GashoTheme.type.sm.scaled(LocalChatScale.current)
    val xs = GashoTheme.type.xs.scaled(LocalChatScale.current)
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalToolResults provides results, LocalMediaSource provides source) {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    // 入力欄が伸び縮みしたときや、ヘッダーを出したとき、一番下にいれば一番下に残る。
                    .onSizeChanged { if (atBottom && shown) listState.requestScrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) },
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (topRow) {
                    item(TOP_ROW) {
                        // いつも同じ高さ。変わっても、見ている所を動かさない。
                        Row(
                            Modifier.fillMaxWidth().height(24.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (failed) {
                                Text("会話を読み込めませんでした：${state?.error}", Modifier.weight(1f, fill = false), style = xs, color = GashoTheme.tailwind.red400, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (start > 0) RetryButton(onLoadOlder)
                            } else if (loading) {
                                Spinner(14.dp, muted)
                                Text("前の会話を読み込んでいます…", style = xs, color = muted)
                            }
                        }
                    }
                }
                if (errorRow) {
                    item("error") {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("会話を読み込めませんでした：$error", style = sm, color = GashoTheme.tailwind.red400, textAlign = TextAlign.Center)
                            // 最新のページは、セッションを開いたときと working server がつながったときに 1 回だけ頼む。
                            RetryButton(onRetry)
                        }
                    }
                }
                if (message != null) {
                    item(MESSAGE) { Text(message, Modifier.fillMaxWidth(), style = sm, color = muted, textAlign = TextAlign.Center) }
                } else {
                    items(items, key = { it.key }) { TranscriptRow(it) }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
            LatestButton(visible = shown && !atBottom, listState = listState, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp))
            footer?.invoke()
        }
    }
}

/** 組み立てのあいだに読み書きする、最後に出した行の数（状態にすると、書いたときに組み立て直す）。 */
private class Seen {
    var count = 0
}

/** 一番下まで、あと何 px か（一番下の行が見えていなければ大きな値）。 */
private fun distanceToEnd(state: LazyListState): Float {
    val info = state.layoutInfo
    val last = info.visibleItemsInfo.lastOrNull() ?: return 0f
    if (last.index < info.totalItemsCount - 1) return Float.MAX_VALUE
    return (last.offset + last.size + info.afterContentPadding - info.viewportEndOffset).toFloat().coerceAtLeast(0f)
}

/** 読み込んだ所の上まで、あと何 px か。見えていない上の行は、見えている行の平均の高さで見積もる。まだ並べていなければ null。 */
private fun distanceToTop(state: LazyListState): Float? {
    val info = state.layoutInfo
    val visible = info.visibleItemsInfo
    val first = visible.firstOrNull() ?: return null
    val average = visible.sumOf { it.size }.toFloat() / visible.size
    return first.index * average - first.offset + info.beforeContentPadding
}

/** 「もう一度」（`rounded-full border border-border px-2.5 py-0.5 text-xs`）。 */
@Composable
private fun RetryButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(Modifier.clip(shape).tappable(onClick = onClick).cssBorder(GashoTheme.colors.border, shape).padding(horizontal = 10.dp, vertical = 2.dp)) {
        Text("もう一度", style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground)
    }
}

/** 「最新の発言へ」（`size-10 rounded-full bg-neutral-800/70 text-neutral-100 shadow-lg ring-1 ring-white/15`）。 */
@Composable
private fun LatestButton(visible: Boolean, listState: LazyListState, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val reduce = GashoTheme.reduceMotion
    val tw = GashoTheme.tailwind
    val spec = tween<Float>(if (reduce) 0 else 160)
    AnimatedVisibility(
        visible,
        modifier,
        enter = fadeIn(spec) + scaleIn(spec, 0.8f, TransformOrigin.Center) + slideInVertically(tween(if (reduce) 0 else 160)) { (it * 6f / 40f).toInt() },
        exit = fadeOut(spec) + scaleOut(spec, 0.8f, TransformOrigin.Center) + slideOutVertically(tween(if (reduce) 0 else 160)) { (it * 6f / 40f).toInt() },
    ) {
        Box(
            Modifier
                .size(40.dp)
                .shadow(10.dp, CircleShape, clip = false)
                .ring(tw.white.copy(alpha = 0.15f), 20.dp)
                .clip(CircleShape)
                .background(tw.neutral800.copy(alpha = 0.7f))
                .tappable {
                    scope.launch {
                        val last = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                        if (reduce) listState.scrollToItem(last) else listState.animateScrollToItem(last)
                    }
                }
                .semantics { contentDescription = "最新の発言へ" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Lucide.ArrowDown, contentDescription = null, size = 20.dp, tint = tw.neutral100)
        }
    }
}
