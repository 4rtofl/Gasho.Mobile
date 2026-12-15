// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.gassho

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.Foundation.NSData
import platform.Foundation.create

// Web（Safari の Web Audio）と同じく、消音モードでは鳴らさず、ほかのアプリの音を止めない（Ambient）。
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal actual fun loadSound(wav: ByteArray): Sound? = runCatching {
    AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, error = null)
    val data = wav.usePinned { NSData.create(bytes = it.addressOf(0), length = wav.size.toULong()) }
    val player = AVAudioPlayer(data = data, error = null)
    player.prepareToPlay()
    object : Sound {
        override fun play() {
            player.currentTime = 0.0
            player.play()
        }

        override fun release() = player.stop()
    }
}.getOrNull()
