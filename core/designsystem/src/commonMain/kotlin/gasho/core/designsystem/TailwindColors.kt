package gasho.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * 画面で使う Tailwind CSS 4 の色。Tailwind の `oklch` の値を、数字を変えずに写す（docs/architecture.md の「色」）。
 * 使う色だけを、初めて使う回に足す。画面からは `GashoTheme.tailwind` で読む。
 */
object TailwindColors {
    /** `red-400`。登録の画面のエラーの文字。 */
    val red400: Color = oklch(0.704, 0.191, 22.216)
}
