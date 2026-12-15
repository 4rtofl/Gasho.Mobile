// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import kotlin.time.Clock

/** 今の時刻を読む時計。アプリは端末の時計、テストは止めた時計を渡す。 */
val LocalClock = staticCompositionLocalOf<Clock> { Clock.System }

/** 「昨日」などを数える暦の時間帯。アプリは端末の時間帯、テストは Web の見本と同じ日本時間を渡す。 */
val LocalTimeZone = staticCompositionLocalOf { TimeZone.currentSystemDefault() }

/**
 * 今の時刻（エポックからのミリ秒）。[intervalMillis] ごとに描き直す（Web の `useNow`、30 秒ごと）。
 * 「3 分前」のような、時刻で変わる表示に使う。
 */
@Composable
fun rememberNow(intervalMillis: Long = 30_000): Long {
    val clock = LocalClock.current
    var now by remember(clock) { mutableLongStateOf(clock.now().toEpochMilliseconds()) }
    LaunchedEffect(clock, intervalMillis) {
        while (true) {
            delay(intervalMillis)
            now = clock.now().toEpochMilliseconds()
        }
    }
    return now
}
