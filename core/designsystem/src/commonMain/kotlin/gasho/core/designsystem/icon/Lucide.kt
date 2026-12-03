// tools/lucide/generate.py が作る。手で直さず、tools/lucide/icons.txt に名前を足して流し直す。
package gasho.core.designsystem.icon

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Web と同じ絵（lucide 1.72.0。Web の lucide-react と同じ版）。名前は lucide の名前を PascalCase にしたもの。
 * ライセンスは ISC（composeResources/files/licenses/lucide_isc.txt）。
 */
object Lucide {
    /** `bell`（線の太さ 2.5） */
    val BellStroke2_5: ImageVector by lazy {
        lucide("BellStroke2_5", strokeWidth = 2.5f) {
            path("M10.268 21a2 2 0 0 0 3.464 0")
            path("M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326")
        }
    }

    /** `book-open` */
    val BookOpen: ImageVector by lazy {
        lucide("BookOpen") {
            path("M12 5v16")
            path("M20.001 19A2 2 0 0022 17V5a2 2 0 00-1.999-2L16 3.002A5 5 0 0012 5a5 5 0 00-4-2H4a2 2 0 00-2 2v12a2 2 0 001.999 2H8a5 5 0 014 2 5 5 0 014-2z")
        }
    }

    /** `chevron-right` */
    val ChevronRight: ImageVector by lazy {
        lucide("ChevronRight") {
            path("m9 18 6-6-6-6")
        }
    }

    /** `folder-git-2` */
    val FolderGit2: ImageVector by lazy {
        lucide("FolderGit2") {
            path("M18 19a5 5 0 0 1-5-5v8")
            path("M9 20H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H20a2 2 0 0 1 2 2v5")
            path("M11 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z")
            path("M18 19a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z")
        }
    }

    /** `grip-vertical` */
    val GripVertical: ImageVector by lazy {
        lucide("GripVertical") {
            path("M8 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
            path("M8 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
            path("M8 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
            path("M14 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
            path("M14 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
            path("M14 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
        }
    }

    /** `house` */
    val House: ImageVector by lazy {
        lucide("House") {
            path("M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8")
            path("M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z")
        }
    }

    /** `key-round` */
    val KeyRound: ImageVector by lazy {
        lucide("KeyRound") {
            path("M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z")
            path("M16 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", filled = true)
        }
    }

    /** `list-filter` */
    val ListFilter: ImageVector by lazy {
        lucide("ListFilter") {
            path("M2 5h20")
            path("M6 12h12")
            path("M9 19h6")
        }
    }

    /** `list-restart` */
    val ListRestart: ImageVector by lazy {
        lucide("ListRestart") {
            path("M21 5H3")
            path("M7 12H3")
            path("M7 19H3")
            path("M12 18a5 5 0 0 0 9-3 4.5 4.5 0 0 0-4.5-4.5c-1.33 0-2.54.54-3.41 1.41L11 14")
            path("M11 10v4h4")
        }
    }

    /** `panel-left` */
    val PanelLeft: ImageVector by lazy {
        lucide("PanelLeft") {
            path("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
            path("M9 3v18")
        }
    }

    /** `pencil` */
    val Pencil: ImageVector by lazy {
        lucide("Pencil") {
            path("M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z")
            path("m15 5 4 4")
        }
    }

    /** `puzzle` */
    val Puzzle: ImageVector by lazy {
        lucide("Puzzle") {
            path("M15.39 4.39a1 1 0 0 0 1.68-.474 2.5 2.5 0 1 1 3.014 3.015 1 1 0 0 0-.474 1.68l1.683 1.682a2.414 2.414 0 0 1 0 3.414L19.61 15.39a1 1 0 0 1-1.68-.474 2.5 2.5 0 1 0-3.014 3.015 1 1 0 0 1 .474 1.68l-1.683 1.682a2.414 2.414 0 0 1-3.414 0L8.61 19.61a1 1 0 0 0-1.68.474 2.5 2.5 0 1 1-3.014-3.015 1 1 0 0 0 .474-1.68l-1.683-1.682a2.414 2.414 0 0 1 0-3.414L4.39 8.61a1 1 0 0 1 1.68.474 2.5 2.5 0 1 0 3.014-3.015 1 1 0 0 1-.474-1.68l1.683-1.682a2.414 2.414 0 0 1 3.414 0z")
        }
    }

    /** `settings` */
    val Settings: ImageVector by lazy {
        lucide("Settings") {
            path("M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915")
            path("M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
        }
    }

    /** `trash` */
    val Trash: ImageVector by lazy {
        lucide("Trash") {
            path("M10 11v6")
            path("M14 11v6")
            path("M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6")
            path("M3 6h18")
            path("M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2")
        }
    }

    /** `x` */
    val X: ImageVector by lazy {
        lucide("X") {
            path("M18 6 6 18")
            path("m6 6 12 12")
        }
    }
}
