# SPDX-FileCopyrightText: 2026 4rtofl
#
# SPDX-License-Identifier: MPL-2.0

"""ロゴの合掌の拍手の音を、Gasho.Web の `apps/web/src/assets/clap.mp3` から作る。

Web は鳴らすたびに、録音の前の無音を飛ばし、大きさをそろえる（`lib/clap.ts` の `load` と、`lib/gassho.ts` の `soundStart`）。
アプリは同じ計算を前もって済ませた WAV（16 bit）を持ち、端末ごとの部品でそのまま鳴らす。

    python3 tools/clap/clap.py <Gasho.Web>/apps/web/src/assets/clap.mp3 feature/gassho/src/commonMain/composeResources/files/clap.wav

MP3 を読むのに ffmpeg を使う。
"""

import array
import subprocess
import sys
import wave

# Web の lib/clap.ts の値。
LOUDNESS = 0.7
MAX_GAIN = 4
LEAD_IN = 0.002


def main(source: str, target: str) -> None:
    probe = subprocess.run(
        ["ffprobe", "-v", "error", "-select_streams", "a:0", "-show_entries", "stream=sample_rate,channels", "-of", "default=nw=1:nk=1", source],
        check=True,
        capture_output=True,
        text=True,
    ).stdout.strip()
    rate, channels = (int(v) for v in probe.split())
    raw = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", source, "-f", "f32le", "-"], check=True, capture_output=True).stdout
    samples = array.array("f")
    samples.frombytes(raw)
    frames = len(samples) // channels
    per_channel = [samples[c::channels] for c in range(channels)]

    # soundStart: 一番大きい値と、どれかの channel でその 10 分の 1 以上になる最初の sample。
    peak = max(abs(v) for v in samples)
    level = peak / 10
    start = min((next((i for i, v in enumerate(ch) if abs(v) >= level and peak > 0), frames) for ch in per_channel), default=0)
    if start >= frames:
        start = 0
    offset = max(0.0, start / rate - LEAD_IN)
    gain = min(MAX_GAIN, LOUDNESS / peak) if peak > 0 else 1.0

    first = round(offset * rate)
    out = array.array("h")
    for i in range(first, frames):
        for ch in per_channel:
            out.append(max(-32768, min(32767, round(ch[i] * gain * 32767))))
    with wave.open(target, "wb") as w:
        w.setnchannels(channels)
        w.setsampwidth(2)
        w.setframerate(rate)
        w.writeframes(out.tobytes())
    print(f"rate={rate} channels={channels} peak={peak:.4f} start={start} offset={offset:.6f}s gain={gain:.4f} frames={frames - first}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
