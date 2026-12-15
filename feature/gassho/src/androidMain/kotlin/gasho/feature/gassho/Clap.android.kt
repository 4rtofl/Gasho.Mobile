// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.gassho

import android.media.AudioAttributes
import android.media.MediaDataSource
import android.media.MediaPlayer

// Web の音（Web Audio）と同じく、メディアの音量で鳴らす。
internal actual fun loadSound(wav: ByteArray): Sound? = runCatching {
    val player = MediaPlayer()
    try {
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        player.setDataSource(BytesSource(wav))
        player.prepare()
    } catch (e: Exception) {
        player.release()
        throw e
    }
    object : Sound {
        override fun play() {
            player.seekTo(0)
            player.start()
        }

        override fun release() = player.release()
    }
}.getOrNull()

private class BytesSource(private val bytes: ByteArray) : MediaDataSource() {
    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position >= bytes.size) return -1
        val count = minOf(size.toLong(), bytes.size - position).toInt()
        bytes.copyInto(buffer, offset, position.toInt(), position.toInt() + count)
        return count
    }

    override fun getSize(): Long = bytes.size.toLong()

    override fun close() = Unit
}
