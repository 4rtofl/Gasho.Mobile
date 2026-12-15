// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.setSingletonImageLoaderFactory
import coil3.test.FakeImage
import coil3.test.FakeImageLoaderEngine
import gasho.core.client.ApiException
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.LayerHost
import gasho.core.protocol.SentFile
import gasho.core.protocol.SentFileKind
import gasho.core.protocol.SentFiles
import gasho.core.testing.capturePhoneScreen
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test
import kotlin.test.assertEquals

private val SOURCE = MediaSource("m-1", "s-1", online = true, connected = true, origin = "http://100.64.0.1:7740")

private const val OUT = "/home/u/repos/app/out"

/** ただのファイル 2 つと動画（名前で出し、押すと共有シートに渡す）。 */
private val FILES = SentFiles(
    files = listOf(
        SentFile("$OUT/report.zip", SentFileKind.File),
        SentFile("$OUT/仕様書.pdf", SentFileKind.File),
        SentFile("$OUT/demo.mp4", SentFileKind.Video),
    ),
    caption = "ビルドの成果物です。",
)

/** 画像 1 つ（そのまま出し、ビューアーの「共有」で渡す）。 */
private val PICTURE = SentFiles(files = listOf(SentFile("$OUT/screen.png", SentFileKind.Image)))

/** 送られたファイルを、共有シートに渡す所（[share]）と一緒に描く。 */
@Composable
private fun Sent(sent: SentFiles, share: SentFileShare?, source: MediaSource = SOURCE) {
    CompositionLocalProvider(LocalMediaSource provides source, LocalSentFileShare provides share) { SentFilesView(sent, error = null) }
}

/** 画像を Gasho サーバーから読まず、同じ色の 1 枚で描く。 */
@OptIn(ExperimentalCoilApi::class)
@Composable
private fun FakeImages() {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .components { add(FakeImageLoaderEngine.Builder().default(FakeImage(width = 320, height = 200, color = 0xFF3B82F6.toInt())).build()) }
            .build()
    }
}

/** [action] で渡す（取る）共有。 */
@Composable
private fun rememberShare(action: suspend (String, String) -> Unit): SentFileShare {
    val scope = rememberCoroutineScope()
    return remember { SentFileShare(scope, action) }
}

/**
 * 送られたファイルを共有シートに渡す所（4rtofl/Gasho.Epic#73）。Web では、ただのファイルは名前を押すと、画像・動画はビューアーの
 * 「保存」で保存する。アプリは、ただのファイルと動画は名前を押すと、画像はビューアーの「共有」で、端末の共有シートに渡す。
 */
@OptIn(ExperimentalTestApi::class)
class SentFilesShareTest {
    @Test
    fun 名前の札に共有の絵を出し_取っている途中と渡せなかった理由を出す() = capturePhoneScreen("sent_files_share") {
        val idle = rememberShare { _, _ -> }
        val busy = rememberShare { _, _ -> awaitCancellation() }
        val failed = rememberShare { _, _ -> throw ApiException(404, "この会話で Claude が送ったファイルではありません。") }
        LaunchedEffect(Unit) {
            busy.share(SOURCE.url(FILES.files[0]), "report.zip")
            failed.share(SOURCE.url(FILES.files[1]), "仕様書.pdf")
        }
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
            Sent(FILES, idle)
            Sent(FILES, busy)
            Sent(FILES, failed)
            // working server がオフラインなら、渡せない（今までどおり名前だけ）。
            Sent(FILES, idle, SOURCE.copy(online = false))
        }
    }

    @Test
    fun 画像はビューアーの共有で渡す() = capturePhoneScreen(
        "sent_files_viewer_share",
        before = { onNodeWithContentDescription("screen.png").performClick() },
    ) {
        FakeImages()
        Sent(PICTURE, rememberShare { _, _ -> awaitCancellation() })
    }

    @Test
    fun ビューアーで渡せなかったら理由を出す() = capturePhoneScreen(
        "sent_files_viewer_share_error",
        before = {
            onNodeWithContentDescription("screen.png").performClick()
            onNodeWithContentDescription("共有").performClick()
        },
    ) {
        FakeImages()
        Sent(PICTURE, rememberShare { _, _ -> throw ApiException(502, "working server がオフラインです。") })
    }

    @Test
    fun ただのファイルと動画は名前を押すと_その_URL_と名前で渡す() = runDesktopComposeUiTest {
        val asked = mutableListOf<Pair<String, String>>()
        setContent {
            GashoTheme {
                LayerHost {
                    FakeImages()
                    Column {
                        Sent(FILES, rememberShare { url, name -> asked += url to name })
                        Sent(PICTURE, rememberShare { url, name -> asked += url to name })
                    }
                }
            }
        }
        onNodeWithText("report.zip").performClick()
        waitForIdle()
        onNodeWithText("demo.mp4").performClick()
        waitForIdle()
        onNodeWithContentDescription("screen.png").performClick()
        onNodeWithContentDescription("共有").performClick()
        waitForIdle()
        assertEquals(
            listOf(
                "http://100.64.0.1:7740/media/m-1/s-1?path=%2Fhome%2Fu%2Frepos%2Fapp%2Fout%2Freport.zip" to "report.zip",
                "http://100.64.0.1:7740/media/m-1/s-1?path=%2Fhome%2Fu%2Frepos%2Fapp%2Fout%2Fdemo.mp4" to "demo.mp4",
                "http://100.64.0.1:7740/media/m-1/s-1?path=%2Fhome%2Fu%2Frepos%2Fapp%2Fout%2Fscreen.png" to "screen.png",
            ),
            asked,
        )
    }

    @Test
    fun 共有の処理が無い所とオフラインでは_名前を押しても何もしない() = runDesktopComposeUiTest {
        val asked = mutableListOf<String>()
        setContent {
            GashoTheme {
                LayerHost {
                    Column {
                        Sent(FILES, null)
                        Sent(SentFiles(listOf(SentFile("$OUT/other.zip", SentFileKind.File))), rememberShare { url, _ -> asked += url }, SOURCE.copy(online = false))
                    }
                }
            }
        }
        onNodeWithText("report.zip").performClick()
        onNodeWithText("other.zip").performClick()
        waitForIdle()
        assertEquals(emptyList(), asked)
    }
}
