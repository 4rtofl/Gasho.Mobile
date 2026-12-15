// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.gassho

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import gasho.feature.gassho.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// 拍手の音（Web の `lib/clap.ts`）。録音は Freesound の Landau00 の "HandClap1.wav"（CC0。
// https://freesound.org/people/Landau00/sounds/463687/）の MP3 の試聴版で、Web の `assets/clap.mp3` と同じもの。
// Web が鳴らすときに飛ばす前の無音と、そろえる大きさは、tools/clap/clap.py で前もって済ませて `files/clap.wav` にした。

/** 端末で鳴らす音。 */
internal interface Sound {
    fun play()

    fun release()
}

/** WAV（16 bit）の [wav] を、端末の部品で鳴らせるようにする。鳴らせない端末なら null（音なしで続ける）。 */
internal expect fun loadSound(wav: ByteArray): Sound?

/** 拍手の音を読み込み、画面から外れたら片付ける。読み込む前に [Clap.play] を呼んでも、何も鳴らさない。 */
@Composable
internal fun rememberClap(): Clap {
    val clap = remember { Clap() }
    LaunchedEffect(clap) {
        clap.sound = withContext(Dispatchers.Default) { runCatching { loadSound(Res.readBytes("files/clap.wav")) }.getOrNull() }
    }
    DisposableEffect(clap) { onDispose { clap.sound?.release() } }
    return clap
}

internal class Clap {
    var sound: Sound? = null

    fun play() {
        sound?.play()
    }
}
