// tools/lucide/generate.py が作る。手で直さず、tools/lucide/icons.txt に名前を足して流し直す。
package gasho.core.designsystem.icon

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Web と同じ絵（lucide 1.72.0。Web の lucide-react と同じ版）。名前は lucide の名前を PascalCase にしたもの。
 * ライセンスは ISC（composeResources/files/licenses/lucide_isc.txt）。
 */
object Lucide {
    /** `key-round` */
    val KeyRound: ImageVector by lazy {
        lucide("KeyRound") {
            path("M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z")
            path("M16 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", filled = true)
        }
    }
}
