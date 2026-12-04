package gasho.core.designsystem.markdown

import androidx.compose.ui.platform.ClipEntry

/** クリップボードに置く文字（環境ごとに作り方が違う）。 */
expect fun plainTextClip(text: String): ClipEntry
