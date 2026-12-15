// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.gassho

import java.io.ByteArrayInputStream
import javax.sound.sampled.AudioSystem

internal actual fun loadSound(wav: ByteArray): Sound? = runCatching {
    val clip = AudioSystem.getClip()
    clip.open(AudioSystem.getAudioInputStream(ByteArrayInputStream(wav)))
    object : Sound {
        override fun play() {
            clip.stop()
            clip.framePosition = 0
            clip.start()
        }

        override fun release() = clip.close()
    }
}.getOrNull()
