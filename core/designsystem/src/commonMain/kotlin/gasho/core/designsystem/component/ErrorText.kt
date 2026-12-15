// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import gasho.core.designsystem.GashoTheme

/** 操作が失敗した理由（Web の `text-sm text-red-400` と `role="alert"`）。出たときに読み上げる。 */
@Composable
fun ErrorText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = GashoTheme.type.sm,
        color = GashoTheme.tailwind.red400,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Assertive },
    )
}
