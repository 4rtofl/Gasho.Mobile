// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.atLeastSm
import gasho.core.designsystem.component.CloseOnBack
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Layer
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.checkers
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.isDesktop
import gasho.core.designsystem.markdown.LocalChatScale
import gasho.core.designsystem.markdown.scaled
import gasho.core.designsystem.medium
import gasho.core.designsystem.relaxed
import gasho.core.designsystem.tabularNums
import gasho.core.protocol.SentFile
import gasho.core.protocol.SentFileKind
import gasho.core.protocol.SentFiles
import kotlin.math.min

// Web の `components/sent-files.tsx` の写し（Gasho.Web de26cba、0e135fa の「つなぎ直したら読み直す」を含む）。Claude が送った
// ファイル（Claude Code の SendUserFile）を会話の中に: 画像はそのまま、ほかのファイルは名前で。画像は、出すときに Gasho サーバーを
// 通して working server から読む（GET /media/…）ので、今のファイルの中身を出す。動画はアプリでは再生できないので、名前で出す。
// Web の保存の代わりに、ただのファイルと動画は名前を押すと、画像はビューアーの「共有」で、端末の共有シートに渡す（SentFileShare.kt）。

/** 会話を出しているセッション（画像を読む所）。[online]: その working server がつながっている（つながっているときだけ読める）。 */
data class MediaSource(
    val machine: String,
    val sessionId: String,
    val online: Boolean,
    /** Gasho サーバーとつながっているか。つなぎ直したら、読めなかった画像を読み直す。 */
    val connected: Boolean,
    /** Gasho サーバーの origin（`http://100.64.0.1:7740`）。 */
    val origin: String,
) {
    fun url(file: SentFile): String = origin.trimEnd('/') + mediaUrl(machine, sessionId, file.path)
}

val LocalMediaSource = staticCompositionLocalOf<MediaSource?> { null }

/**
 * 画像の置き場の高さ: 1 つだけなら大きい置き場（`h-60 md:h-80`）、いくつもなら 2 列（幅の広い形では 3 列）の升（`h-32 md:h-40`）。
 * 来る前と後で同じ高さにし、会話を動かさない。
 */
@Composable
private fun slotHeight(): Dp = if (isDesktop()) 320.dp else 240.dp

@Composable
private fun cellHeight(): Dp = if (isDesktop()) 160.dp else 128.dp

/** 縦横の比を保ち、置き場に入るまで縮める。元の大きさ（画像の 1 px を 1dp）より大きくはしない（Web の `max-h-full max-w-full`）。 */
private class FitNoLarger(private val density: Float) : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
        val s = min(density, min(dstSize.width / srcSize.width, dstSize.height / srcSize.height))
        return ScaleFactor(s, s)
    }
}

@Composable
private fun fitNoLarger(): ContentScale {
    val density = LocalDensity.current.density
    return remember(density) { FitNoLarger(density) }
}

/** 1 回の呼び出しで送ったファイル: 画像（1 つなら大きく、いくつもなら升に）、ほかのファイルの名前、Claude の添えた文。[error]: 呼び出しが失敗した（結果が理由を言う）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SentFilesView(sent: SentFiles, error: String?) {
    val source = LocalMediaSource.current
    val share = LocalSentFileShare.current
    var viewing by remember { mutableStateOf<Int?>(null) }
    val layout = sentFilesLayout(sent.files, sent.attach == true)
    val canShow = source?.online == true
    val images = layout.shown.filter { it.kind == SentFileKind.Image }
    // 動画は再生できないので、大きく見る画像の中に入れない。
    val viewable = layout.viewable.filter { it.kind == SentFileKind.Image }
    val open = { f: SentFile -> viewing = viewable.indexOf(f) }
    val muted = GashoTheme.colors.mutedForeground
    val xs = GashoTheme.type.xs.scaled(LocalChatScale.current)
    Column(
        Modifier.semantics { contentDescription = "Claude が送ったファイル" },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (layout.shown.isNotEmpty() && !canShow) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.ImageOff, contentDescription = null, size = 14.dp, tint = muted)
                Text(
                    if (source != null) "working server がオフラインのため、画像と動画を表示できません。" else "画像と動画は、セッションの画面で表示します。",
                    style = xs,
                    color = muted,
                )
            }
        }
        if (canShow && source != null) {
            if (images.size == 1) {
                Picture(images[0], source, cell = false) { open(images[0]) }
            } else if (images.size > 1) {
                // `grid-cols-2 md:grid-cols-3`
                val columns = if (isDesktop()) 3 else 2
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (row in images.chunked(columns)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (f in row) Box(Modifier.weight(1f)) { Picture(f, source, cell = true) { open(f) } }
                            repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        // 出せないときは、出すはずだった画像も名前で。
        val chips = if (canShow) layout.shown.filter { it.kind == SentFileKind.Video } + layout.listed else sent.files
        if (chips.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (f in chips) {
                    val icon = when (f.kind) {
                        SentFileKind.Image -> Lucide.Image
                        SentFileKind.Video -> Lucide.Film
                        else -> Lucide.FileText
                    }
                    val name = fileName(f.path)
                    // 画像はビューアーで出し、そこから渡す。
                    val url = if (canShow && source != null && share != null && f.kind != SentFileKind.Image) source.url(f) else null
                    FileChip(
                        name,
                        icon,
                        trailing = if (url != null) Lucide.Share else null,
                        busy = url != null && share?.busy == url,
                        onClick = when {
                            canShow && f.kind == SentFileKind.Image -> ({ open(f) })
                            url != null && share != null -> ({ share.share(url, name) })
                            else -> null
                        },
                    )
                }
            }
        }
        // 渡せなかったら、その理由（Gasho サーバーと working server の言う文）。
        val failure = share?.failure
        if (failure != null && source != null && sent.files.any { source.url(it) == failure.url }) {
            Text("共有できませんでした：${failure.message}", style = xs, color = GashoTheme.tailwind.red400)
        }
        sent.caption?.takeIf { it.isNotEmpty() }?.let {
            val style = GashoTheme.type.xs.copy(fontSize = 13.sp).relaxed.scaled(LocalChatScale.current)
            Text(it, style = style, color = GashoTheme.colors.foreground.copy(alpha = 0.8f))
        }
        error?.let { Text("送れませんでした：$it", style = xs, color = GashoTheme.tailwind.red400) }
    }
    val at = viewing
    if (at != null && at >= 0 && source != null) {
        Viewer(viewable, at, source, share, onIndex = { viewing = it }, onClose = { viewing = null })
    }
}

/** 読めなかったファイル: 行で、または升の中で。 */
@Composable
private fun Unavailable(file: SentFile, cell: Boolean) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(8.dp)
    val text = buildAnnotatedString {
        withStyle(SpanStyle(color = colors.foreground.copy(alpha = 0.8f), fontWeight = FontWeight.Medium)) { append(fileName(file.path)) }
        append("：表示できません（ファイルが消えたか、移された可能性があります）")
    }
    val style = GashoTheme.type.xs.scaled(LocalChatScale.current)
    val box = Modifier.fillMaxWidth().cssBorder(colors.border.copy(alpha = colors.border.alpha * 0.6f), shape).padding(horizontal = 12.dp, vertical = 8.dp)
    if (cell) {
        Column(
            Modifier.height(cellHeight()).clip(shape).background(GashoTheme.tailwind.white.copy(alpha = 0.03f)).then(box),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Lucide.ImageOff, contentDescription = null, size = 16.dp, tint = colors.mutedForeground)
            Text(text, style = style, color = colors.mutedForeground, textAlign = TextAlign.Center)
        }
    } else {
        Row(box, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.ImageOff, contentDescription = null, size = 16.dp, tint = colors.mutedForeground)
            Text(text, style = style, color = colors.mutedForeground)
        }
    }
}

/** 置き場の中の画像。押すと大きく出す。読めなかったら、そう言う（Gasho サーバーにつなぎ直したら読み直す）。 */
@Composable
private fun Picture(file: SentFile, source: MediaSource, cell: Boolean, onOpen: () -> Unit) {
    val src = source.url(file)
    // Gasho サーバーが離れていたせいで読めなかっただけかもしれない。
    var failed by remember(src, source.connected) { mutableStateOf(false) }
    if (failed) {
        Unavailable(file, cell)
        return
    }
    val name = fileName(file.path)
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(if (cell) cellHeight() else slotHeight())
            .then(if (cell) Modifier.clip(shape).background(GashoTheme.tailwind.white.copy(alpha = 0.03f)) else Modifier)
            .tappable(onClick = onOpen),
        contentAlignment = if (cell) Alignment.Center else Alignment.CenterStart,
    ) {
        val painter = rememberAsyncImagePainter(src, onError = { failed = true })
        Image(
            painter,
            contentDescription = name,
            modifier = Modifier.clip(shape).checkers().cssBorder(GashoTheme.colors.border.let { it.copy(alpha = it.alpha * 0.6f) }, shape),
            contentScale = fitNoLarger(),
        )
    }
}

/** 大きく見る所のボタン（`size-9 rounded-full text-white/85`）。 */
@Composable
private fun ViewerButton(label: String, icon: ImageVector, modifier: Modifier = Modifier, busy: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier
            .size(36.dp)
            .clip(CircleShape)
            .tappable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        val tint = GashoTheme.tailwind.white.copy(alpha = 0.85f)
        if (busy) Spinner(20.dp, tint) else Icon(icon, contentDescription = null, size = 20.dp, tint = tint)
    }
}

/**
 * 呼び出しの画像を 1 つずつ、画面いっぱいに。画像は画面に入るように出し、押すと元の大きさで出して動かして見られる。左右の
 * ボタンでほかの画像へ。画像の横を押すと閉じる。
 */
@Composable
private fun Viewer(files: List<SentFile>, index: Int, source: MediaSource, share: SentFileShare?, onIndex: (Int) -> Unit, onClose: () -> Unit) {
    val file = files.getOrNull(index) ?: return
    val src = source.url(file)
    var actual by remember(index) { mutableStateOf(false) }
    var failed by remember(index) { mutableStateOf(false) }
    val many = files.size > 1
    val go = { step: Int -> onIndex((index + step + files.size) % files.size) }
    val white = GashoTheme.tailwind.white
    Layer {
        CloseOnBack(onClose = onClose)
        Column(Modifier.fillMaxSize().background(GashoTheme.tailwind.black.copy(alpha = 0.9f)).pointerInput(Unit) { detectTapGestures { } }) {
            // `px-2 py-1.5 sm:px-3`
            val padX = if (atLeastSm()) 12.dp else 8.dp
            Row(Modifier.fillMaxWidth().padding(horizontal = padX, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    fileName(file.path),
                    Modifier.weight(1f).padding(horizontal = 4.dp),
                    style = GashoTheme.type.sm.medium,
                    color = white,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (many) Text("${index + 1} / ${files.size}", Modifier.padding(horizontal = 4.dp), style = GashoTheme.type.xs.tabularNums, color = white.copy(alpha = 0.6f))
                // Web の「保存」の代わり。
                if (share != null) ViewerButton("共有", Lucide.Share, busy = share.busy == src) { share.share(src, fileName(file.path)) }
                ViewerButton("閉じる", Lucide.X, onClick = onClose)
            }
            share?.failure?.takeIf { it.url == src }?.let {
                Text(
                    "共有できませんでした：${it.message}",
                    Modifier.fillMaxWidth().padding(horizontal = padX + 4.dp, vertical = 4.dp),
                    style = GashoTheme.type.xs,
                    color = GashoTheme.tailwind.red400,
                )
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().pointerInput(onClose) { detectTapGestures { onClose() } }) {
                val painter = rememberAsyncImagePainter(src, onError = { failed = true })
                when {
                    failed -> Text(
                        "表示できません（ファイルが消えたか、移された可能性があります）",
                        Modifier.align(Alignment.Center).padding(24.dp),
                        style = GashoTheme.type.sm,
                        color = white.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                    )
                    actual -> {
                        val viewW = maxWidth
                        val viewH = maxHeight
                        val state by painter.state.collectAsState()
                        val px = (state as? AsyncImagePainter.State.Success)?.painter?.intrinsicSize
                        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                            Box(Modifier.sizeIn(minWidth = viewW, minHeight = viewH).padding(8.dp), contentAlignment = Alignment.Center) {
                                Image(
                                    painter,
                                    contentDescription = fileName(file.path),
                                    // CSS と同じく、画像の 1 px を 1dp で出す。
                                    modifier = (if (px != null) Modifier.size(px.width.dp, px.height.dp) else Modifier).tappable { actual = false },
                                    contentScale = ContentScale.FillBounds,
                                )
                            }
                        }
                    }
                    else -> Image(
                        painter,
                        contentDescription = fileName(file.path),
                        modifier = Modifier.align(Alignment.Center).padding(8.dp).tappable { actual = true },
                        contentScale = fitNoLarger(),
                    )
                }
                if (many) {
                    val back = GashoTheme.tailwind.black.copy(alpha = 0.4f)
                    ViewerButton("前へ", Lucide.ChevronLeft, Modifier.align(Alignment.CenterStart).padding(start = 8.dp).background(back, CircleShape)) { go(-1) }
                    ViewerButton("次へ", Lucide.ChevronRight, Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).background(back, CircleShape)) { go(1) }
                }
            }
        }
    }
}
