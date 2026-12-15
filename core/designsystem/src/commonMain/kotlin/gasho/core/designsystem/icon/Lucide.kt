// tools/lucide/generate.py が作る。手で直さず、tools/lucide/icons.txt に名前を足して流し直す。
package gasho.core.designsystem.icon

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Web と同じ絵（lucide 1.72.0。Web の lucide-react と同じ版）。名前は lucide の名前を PascalCase にしたもの。
 * ライセンスは ISC（composeResources/files/licenses/lucide_isc.txt）。
 */
object Lucide {
    /** `arrow-down` */
    val ArrowDown: ImageVector by lazy {
        lucide("ArrowDown") {
            path("M12 5v14")
            path("m19 12-7 7-7-7")
        }
    }

    /** `arrow-left` */
    val ArrowLeft: ImageVector by lazy {
        lucide("ArrowLeft") {
            path("m12 19-7-7 7-7")
            path("M19 12H5")
        }
    }

    /** `bell` */
    val Bell: ImageVector by lazy {
        lucide("Bell") {
            path("M10.268 21a2 2 0 0 0 3.464 0")
            path("M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326")
        }
    }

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

    /** `bot` */
    val Bot: ImageVector by lazy {
        lucide("Bot") {
            path("M12 8V4H8")
            path("M6 8h12a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-8a2 2 0 0 1 2 -2z")
            path("M2 14h2")
            path("M20 14h2")
            path("M15 13v2")
            path("M9 13v2")
        }
    }

    /** `calendar-days` */
    val CalendarDays: ImageVector by lazy {
        lucide("CalendarDays") {
            path("M8 2v3")
            path("M16 2v3")
            path("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
            path("M3 9h18")
            path("M8 13h.01")
            path("M12 13h.01")
            path("M16 13h.01")
            path("M8 17h.01")
            path("M12 17h.01")
            path("M16 17h.01")
        }
    }

    /** `camera` */
    val Camera: ImageVector by lazy {
        lucide("Camera") {
            path("M13.997 4a2 2 0 0 1 1.76 1.05l.486.9A2 2 0 0 0 18.003 7H20a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2h1.997a2 2 0 0 0 1.759-1.048l.489-.904A2 2 0 0 1 10.004 4z")
            path("M9 13a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
        }
    }

    /** `check` */
    val Check: ImageVector by lazy {
        lucide("Check") {
            path("M20 6 9 17l-5-5")
        }
    }

    /** `chevron-down` */
    val ChevronDown: ImageVector by lazy {
        lucide("ChevronDown") {
            path("m6 9 6 6 6-6")
        }
    }

    /** `chevron-left` */
    val ChevronLeft: ImageVector by lazy {
        lucide("ChevronLeft") {
            path("m15 18-6-6 6-6")
        }
    }

    /** `chevron-right` */
    val ChevronRight: ImageVector by lazy {
        lucide("ChevronRight") {
            path("m9 18 6-6-6-6")
        }
    }

    /** `chevrons-up-down` */
    val ChevronsUpDown: ImageVector by lazy {
        lucide("ChevronsUpDown") {
            path("m7 15 5 5 5-5")
            path("m7 9 5-5 5 5")
        }
    }

    /** `circle-arrow-up` */
    val CircleArrowUp: ImageVector by lazy {
        lucide("CircleArrowUp") {
            path("M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z")
            path("m16 12-4-4-4 4")
            path("M12 16V8")
        }
    }

    /** `circle-check` */
    val CircleCheck: ImageVector by lazy {
        lucide("CircleCheck") {
            path("M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z")
            path("m16 9-5.5 5.5L8 12")
        }
    }

    /** `circle-dot` */
    val CircleDot: ImageVector by lazy {
        lucide("CircleDot") {
            path("M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
            path("M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z")
        }
    }

    /** `circle-exclamation-point` */
    val CircleExclamationPoint: ImageVector by lazy {
        lucide("CircleExclamationPoint") {
            path("M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z")
            path("M12 8L12 12")
            path("M12 16L12.01 16")
        }
    }

    /** `circle-stop` */
    val CircleStop: ImageVector by lazy {
        lucide("CircleStop") {
            path("M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z")
            path("M10 9h4a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1z")
        }
    }

    /** `clipboard-list` */
    val ClipboardList: ImageVector by lazy {
        lucide("ClipboardList") {
            path("M9 2h6a1 1 0 0 1 1 1v2a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-2a1 1 0 0 1 1 -1z")
            path("M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2")
            path("M12 11h4")
            path("M12 16h4")
            path("M8 11h.01")
            path("M8 16h.01")
        }
    }

    /** `cloud` */
    val Cloud: ImageVector by lazy {
        lucide("Cloud") {
            path("M17.5 19H9a7 7 0 1 1 6.71-9h1.79a4.5 4.5 0 1 1 0 9Z")
        }
    }

    /** `code` */
    val Code: ImageVector by lazy {
        lucide("Code") {
            path("m16 18 6-6-6-6")
            path("m8 6-6 6 6 6")
        }
    }

    /** `command` */
    val Command: ImageVector by lazy {
        lucide("Command") {
            path("M15 6v12a3 3 0 1 0 3-3H6a3 3 0 1 0 3 3V6a3 3 0 1 0-3 3h12a3 3 0 1 0-3-3")
        }
    }

    /** `copy` */
    val Copy: ImageVector by lazy {
        lucide("Copy") {
            path("M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z")
            path("M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2")
        }
    }

    /** `cpu` */
    val Cpu: ImageVector by lazy {
        lucide("Cpu") {
            path("M12 20v2")
            path("M12 2v2")
            path("M17 20v2")
            path("M17 2v2")
            path("M2 12h2")
            path("M2 17h2")
            path("M2 7h2")
            path("M20 12h2")
            path("M20 17h2")
            path("M20 7h2")
            path("M7 20v2")
            path("M7 2v2")
            path("M6 4h12a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z")
            path("M9 8h6a1 1 0 0 1 1 1v6a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-6a1 1 0 0 1 1 -1z")
        }
    }

    /** `download` */
    val Download: ImageVector by lazy {
        lucide("Download") {
            path("M12 15V3")
            path("M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4")
            path("m7 10 5 5 5-5")
        }
    }

    /** `external-link` */
    val ExternalLink: ImageVector by lazy {
        lucide("ExternalLink") {
            path("M15 3h6v6")
            path("M10 14 21 3")
            path("M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6")
        }
    }

    /** `eye` */
    val Eye: ImageVector by lazy {
        lucide("Eye") {
            path("M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0")
            path("M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
        }
    }

    /** `file-image` */
    val FileImage: ImageVector by lazy {
        lucide("FileImage") {
            path("M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z")
            path("M14 2v5a1 1 0 0 0 1 1h5")
            path("M8 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z")
            path("m20 17-1.296-1.296a2.41 2.41 0 0 0-3.408 0L9 22")
        }
    }

    /** `file-pen` */
    val FilePen: ImageVector by lazy {
        lucide("FilePen") {
            path("M12.659 22H18a2 2 0 0 0 2-2V8a2.4 2.4 0 0 0-.706-1.706l-3.588-3.588A2.4 2.4 0 0 0 14 2H6a2 2 0 0 0-2 2v9.34")
            path("M14 2v5a1 1 0 0 0 1 1h5")
            path("M10.378 12.622a1 1 0 0 1 3 3.003L8.36 20.637a2 2 0 0 1-.854.506l-2.867.837a.5.5 0 0 1-.62-.62l.836-2.869a2 2 0 0 1 .506-.853z")
        }
    }

    /** `file-plus` */
    val FilePlus: ImageVector by lazy {
        lucide("FilePlus") {
            path("M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z")
            path("M14 2v5a1 1 0 0 0 1 1h5")
            path("M9 15h6")
            path("M12 18v-6")
        }
    }

    /** `file-question-mark` */
    val FileQuestionMark: ImageVector by lazy {
        lucide("FileQuestionMark") {
            path("M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z")
            path("M9 9.5a3 2.5 0 016 0c0 2-2 2-3 3.5")
            path("M12 17h.01")
        }
    }

    /** `file-symlink` */
    val FileSymlink: ImageVector by lazy {
        lucide("FileSymlink") {
            path("M4 11V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.706.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h7")
            path("M14 2v5a1 1 0 0 0 1 1h5")
            path("m10 18 3-3-3-3")
        }
    }

    /** `file-text` */
    val FileText: ImageVector by lazy {
        lucide("FileText") {
            path("M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z")
            path("M14 2v5a1 1 0 0 0 1 1h5")
            path("M10 9H8")
            path("M16 13H8")
            path("M16 17H8")
        }
    }

    /** `film` */
    val Film: ImageVector by lazy {
        lucide("Film") {
            path("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
            path("M7 3v18")
            path("M3 7.5h4")
            path("M3 12h18")
            path("M3 16.5h4")
            path("M17 3v18")
            path("M17 7.5h4")
            path("M17 16.5h4")
        }
    }

    /** `fold-vertical` */
    val FoldVertical: ImageVector by lazy {
        lucide("FoldVertical") {
            path("M12 22v-6")
            path("M12 8V2")
            path("M4 12H2")
            path("M10 12H8")
            path("M16 12h-2")
            path("M22 12h-2")
            path("m15 19-3-3-3 3")
            path("m15 5-3 3-3-3")
        }
    }

    /** `folder` */
    val Folder: ImageVector by lazy {
        lucide("Folder") {
            path("M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z")
        }
    }

    /** `folder-down` */
    val FolderDown: ImageVector by lazy {
        lucide("FolderDown") {
            path("M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z")
            path("M12 10v6")
            path("m15 13-3 3-3-3")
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

    /** `folder-minus` */
    val FolderMinus: ImageVector by lazy {
        lucide("FolderMinus") {
            path("M9 13h6")
            path("M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z")
        }
    }

    /** `folder-open` */
    val FolderOpen: ImageVector by lazy {
        lucide("FolderOpen") {
            path("m6 14 1.5-2.9A2 2 0 0 1 9.24 10H20a2 2 0 0 1 1.94 2.5l-1.54 6a2 2 0 0 1-1.95 1.5H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H18a2 2 0 0 1 2 2v2")
        }
    }

    /** `folder-plus` */
    val FolderPlus: ImageVector by lazy {
        lucide("FolderPlus") {
            path("M12 10v6")
            path("M9 13h6")
            path("M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z")
        }
    }

    /** `folder-symlink` */
    val FolderSymlink: ImageVector by lazy {
        lucide("FolderSymlink") {
            path("M2 9.35V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H20a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h7")
            path("m8 16 3-3-3-3")
        }
    }

    /** `folder-x` */
    val FolderX: ImageVector by lazy {
        lucide("FolderX") {
            path("M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z")
            path("m9.5 10.5 5 5")
            path("m14.5 10.5-5 5")
        }
    }

    /** `gauge` */
    val Gauge: ImageVector by lazy {
        lucide("Gauge") {
            path("m12 14 4-4")
            path("M3.34 19a10 10 0 1 1 17.32 0")
        }
    }

    /** `git-branch` */
    val GitBranch: ImageVector by lazy {
        lucide("GitBranch") {
            path("M15 6a9 9 0 0 0-9 9V3")
            path("M15 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
            path("M3 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
        }
    }

    /** `git-fork` */
    val GitFork: ImageVector by lazy {
        lucide("GitFork") {
            path("M9 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
            path("M3 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
            path("M15 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
            path("M18 9v2c0 .6-.4 1-1 1H7c-.6 0-1-.4-1-1V9")
            path("M12 12v3")
        }
    }

    /** `git-pull-request` */
    val GitPullRequest: ImageVector by lazy {
        lucide("GitPullRequest") {
            path("M15 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
            path("M3 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
            path("M13 6h3a2 2 0 0 1 2 2v7")
            path("M6 9L6 21")
        }
    }

    /** `grip-horizontal` */
    val GripHorizontal: ImageVector by lazy {
        lucide("GripHorizontal") {
            path("M11 9a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
            path("M18 9a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
            path("M4 9a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
            path("M11 15a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
            path("M18 15a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
            path("M4 15a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z")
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

    /** `hand` */
    val Hand: ImageVector by lazy {
        lucide("Hand") {
            path("M18 11V6a2 2 0 0 0-2-2a2 2 0 0 0-2 2")
            path("M14 10V4a2 2 0 0 0-2-2a2 2 0 0 0-2 2v2")
            path("M10 10.5V6a2 2 0 0 0-2-2a2 2 0 0 0-2 2v8")
            path("M18 8a2 2 0 1 1 4 0v6a8 8 0 0 1-8 8h-2c-2.8 0-4.5-.86-5.99-2.34l-3.6-3.6a2 2 0 0 1 2.83-2.82L7 15")
        }
    }

    /** `hand-grab` */
    val HandGrab: ImageVector by lazy {
        lucide("HandGrab") {
            path("M18 11.5V9a2 2 0 0 0-2-2a2 2 0 0 0-2 2v1.4")
            path("M14 10V8a2 2 0 0 0-2-2a2 2 0 0 0-2 2v2")
            path("M10 9.9V9a2 2 0 0 0-2-2a2 2 0 0 0-2 2v5")
            path("M6 14a2 2 0 0 0-2-2a2 2 0 0 0-2 2")
            path("M18 11a2 2 0 1 1 4 0v3a8 8 0 0 1-8 8h-4a8 8 0 0 1-8-8 2 2 0 1 1 4 0")
        }
    }

    /** `hourglass` */
    val Hourglass: ImageVector by lazy {
        lucide("Hourglass") {
            path("M5 22h14")
            path("M5 2h14")
            path("M17 22v-4.172a2 2 0 0 0-.586-1.414L12 12l-4.414 4.414A2 2 0 0 0 7 17.828V22")
            path("M7 2v4.172a2 2 0 0 0 .586 1.414L12 12l4.414-4.414A2 2 0 0 0 17 6.172V2")
        }
    }

    /** `house` */
    val House: ImageVector by lazy {
        lucide("House") {
            path("M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8")
            path("M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z")
        }
    }

    /** `image` */
    val Image: ImageVector by lazy {
        lucide("Image") {
            path("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
            path("M7 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z")
            path("m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21")
        }
    }

    /** `image-off` */
    val ImageOff: ImageVector by lazy {
        lucide("ImageOff") {
            path("M2 2L22 22")
            path("M10.41 10.41a2 2 0 1 1-2.83-2.83")
            path("M13.5 13.5L6 21")
            path("M18 12L21 15")
            path("M3.59 3.59A1.99 1.99 0 0 0 3 5v14a2 2 0 0 0 2 2h14c.55 0 1.052-.22 1.41-.59")
            path("M21 15V5a2 2 0 0 0-2-2H9")
        }
    }

    /** `info` */
    val Info: ImageVector by lazy {
        lucide("Info") {
            path("M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z")
            path("M12 16v-4")
            path("M12 8h.01")
        }
    }

    /** `key-round` */
    val KeyRound: ImageVector by lazy {
        lucide("KeyRound") {
            path("M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z")
            path("M16 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", filled = true)
        }
    }

    /** `keyboard` */
    val Keyboard: ImageVector by lazy {
        lucide("Keyboard") {
            path("M10 8h.01")
            path("M12 12h.01")
            path("M14 8h.01")
            path("M16 12h.01")
            path("M18 8h.01")
            path("M6 8h.01")
            path("M7 16h10")
            path("M8 12h.01")
            path("M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2z")
        }
    }

    /** `laptop` */
    val Laptop: ImageVector by lazy {
        lucide("Laptop") {
            path("M18 5a2 2 0 0 1 2 2v8.526a2 2 0 0 0 .212.897l1.068 2.127a1 1 0 0 1-.9 1.45H3.62a1 1 0 0 1-.9-1.45l1.068-2.127A2 2 0 0 0 4 15.526V7a2 2 0 0 1 2-2z")
            path("M20.054 15.987H3.946")
        }
    }

    /** `layers` */
    val Layers: ImageVector by lazy {
        lucide("Layers") {
            path("M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83z")
            path("M2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12")
            path("M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17")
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

    /** `loader-circle` */
    val LoaderCircle: ImageVector by lazy {
        lucide("LoaderCircle") {
            path("M21 12a9 9 0 1 1-6.219-8.56")
        }
    }

    /** `memory-stick` */
    val MemoryStick: ImageVector by lazy {
        lucide("MemoryStick") {
            path("M12 12v-2")
            path("M12 18v-2")
            path("M16 12v-2")
            path("M16 18v-2")
            path("M2 11h1.5")
            path("M20 18v-2")
            path("M20.5 11H22")
            path("M4 18v-2")
            path("M8 12v-2")
            path("M8 18v-2")
            path("M4 6h16a2 2 0 0 1 2 2v6a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-6a2 2 0 0 1 2 -2z")
        }
    }

    /** `message-circle-question-mark` */
    val MessageCircleQuestionMark: ImageVector by lazy {
        lucide("MessageCircleQuestionMark") {
            path("M2.992 16.342a2 2 0 0 1 .094 1.167l-1.065 3.29a1 1 0 0 0 1.236 1.168l3.413-.998a2 2 0 0 1 1.099.092 10 10 0 1 0-4.777-4.719")
            path("M9 9.5a3 2.5 0 016 0c0 2-2 2-3 3.5")
            path("M12 17h.01")
        }
    }

    /** `monitor` */
    val Monitor: ImageVector by lazy {
        lucide("Monitor") {
            path("M4 3h16a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z")
            path("M8 21L16 21")
            path("M12 17L12 21")
        }
    }

    /** `monitor-smartphone` */
    val MonitorSmartphone: ImageVector by lazy {
        lucide("MonitorSmartphone") {
            path("M18 8V6a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v7a2 2 0 0 0 2 2h8")
            path("M10 19v-3.96 3.15")
            path("M7 19h5")
            path("M18 12h2a2 2 0 0 1 2 2v6a2 2 0 0 1 -2 2h-2a2 2 0 0 1 -2 -2v-6a2 2 0 0 1 2 -2z")
        }
    }

    /** `moon` */
    val Moon: ImageVector by lazy {
        lucide("Moon") {
            path("M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401")
        }
    }

    /** `mouse` */
    val Mouse: ImageVector by lazy {
        lucide("Mouse") {
            path("M12 2h0a7 7 0 0 1 7 7v6a7 7 0 0 1 -7 7h-0a7 7 0 0 1 -7 -7v-6a7 7 0 0 1 7 -7z")
            path("M12 6v4")
        }
    }

    /** `mouse-pointer-2` */
    val MousePointer2: ImageVector by lazy {
        lucide("MousePointer2") {
            path("M4.037 4.688a.495.495 0 0 1 .651-.651l16 6.5a.5.5 0 0 1-.063.947l-6.124 1.58a2 2 0 0 0-1.438 1.435l-1.579 6.126a.5.5 0 0 1-.947.063z")
        }
    }

    /** `mouse-pointer-click` */
    val MousePointerClick: ImageVector by lazy {
        lucide("MousePointerClick") {
            path("M14 4.1 12 6")
            path("m5.1 8-2.9-.8")
            path("m6 12-1.9 2")
            path("M7.2 2.2 8 5.1")
            path("M9.037 9.69a.498.498 0 0 1 .653-.653l11 4.5a.5.5 0 0 1-.074.949l-4.349 1.041a1 1 0 0 0-.74.739l-1.04 4.35a.5.5 0 0 1-.95.074z")
        }
    }

    /** `palette` */
    val Palette: ImageVector by lazy {
        lucide("Palette") {
            path("M12 22a1 1 0 0 1 0-20 10 9 0 0 1 10 9 5 5 0 0 1-5 5h-2.25a1.75 1.75 0 0 0-1.4 2.8l.3.4a1.75 1.75 0 0 1-1.4 2.8z")
            path("M13 6.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", filled = true)
            path("M17 10.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", filled = true)
            path("M6 12.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", filled = true)
            path("M8 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", filled = true)
        }
    }

    /** `panel-left` */
    val PanelLeft: ImageVector by lazy {
        lucide("PanelLeft") {
            path("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
            path("M9 3v18")
        }
    }

    /** `panel-top-close` */
    val PanelTopClose: ImageVector by lazy {
        lucide("PanelTopClose") {
            path("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
            path("M3 9h18")
            path("m9 16 3-3 3 3")
        }
    }

    /** `panel-top-open` */
    val PanelTopOpen: ImageVector by lazy {
        lucide("PanelTopOpen") {
            path("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
            path("M3 9h18")
            path("m15 14-3 3-3-3")
        }
    }

    /** `paperclip` */
    val Paperclip: ImageVector by lazy {
        lucide("Paperclip") {
            path("m16 6-8.414 8.586a2 2 0 0 0 2.829 2.829l8.414-8.586a4 4 0 1 0-5.657-5.657l-8.379 8.551a6 6 0 1 0 8.485 8.485l8.379-8.551")
        }
    }

    /** `pencil` */
    val Pencil: ImageVector by lazy {
        lucide("Pencil") {
            path("M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z")
            path("m15 5 4 4")
        }
    }

    /** `pin` */
    val Pin: ImageVector by lazy {
        lucide("Pin") {
            path("M12 17v5")
            path("M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z")
        }
    }

    /** `pin-off` */
    val PinOff: ImageVector by lazy {
        lucide("PinOff") {
            path("M12 17v5")
            path("M15 9.34V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H7.89")
            path("m2 2 20 20")
            path("M9 9v1.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h11")
        }
    }

    /** `plus` */
    val Plus: ImageVector by lazy {
        lucide("Plus") {
            path("M5 12h14")
            path("M12 5v14")
        }
    }

    /** `power` */
    val Power: ImageVector by lazy {
        lucide("Power") {
            path("M12 2v10")
            path("M18.4 6.6a9 9 0 1 1-12.77.04")
        }
    }

    /** `puzzle` */
    val Puzzle: ImageVector by lazy {
        lucide("Puzzle") {
            path("M15.39 4.39a1 1 0 0 0 1.68-.474 2.5 2.5 0 1 1 3.014 3.015 1 1 0 0 0-.474 1.68l1.683 1.682a2.414 2.414 0 0 1 0 3.414L19.61 15.39a1 1 0 0 1-1.68-.474 2.5 2.5 0 1 0-3.014 3.015 1 1 0 0 1 .474 1.68l-1.683 1.682a2.414 2.414 0 0 1-3.414 0L8.61 19.61a1 1 0 0 0-1.68.474 2.5 2.5 0 1 1-3.014-3.015 1 1 0 0 0 .474-1.68l-1.683-1.682a2.414 2.414 0 0 1 0-3.414L4.39 8.61a1 1 0 0 1 1.68.474 2.5 2.5 0 1 0 3.014-3.015 1 1 0 0 1-.474-1.68l1.683-1.682a2.414 2.414 0 0 1 3.414 0z")
        }
    }

    /** `radio` */
    val Radio: ImageVector by lazy {
        lucide("Radio") {
            path("M16.247 7.761a6 6 0 0 1 0 8.478")
            path("M19.075 4.933a10 10 0 0 1 0 14.134")
            path("M4.925 19.067a10 10 0 0 1 0-14.134")
            path("M7.753 16.239a6 6 0 0 1 0-8.478")
            path("M10 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z")
        }
    }

    /** `refresh-cw` */
    val RefreshCw: ImageVector by lazy {
        lucide("RefreshCw") {
            path("M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8")
            path("M21 3v5h-5")
            path("M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16")
            path("M8 16H3v5")
        }
    }

    /** `rocket` */
    val Rocket: ImageVector by lazy {
        lucide("Rocket") {
            path("M12 15v5s3.03-.55 4-2c1.08-1.62 0-5 0-5")
            path("M4.5 16.5c-1.5 1.26-2 5-2 5s3.74-.5 5-2c.71-.84.7-2.13-.09-2.91a2.18 2.18 0 0 0-2.91-.09")
            path("M9 12a22 22 0 0 1 2-3.95A12.88 12.88 0 0 1 22 2c0 2.72-.78 7.5-6 11a22.4 22.4 0 0 1-4 2z")
            path("M9 12H4s.55-3.03 2-4c1.62-1.08 5 .05 5 .05")
        }
    }

    /** `rotate-ccw` */
    val RotateCcw: ImageVector by lazy {
        lucide("RotateCcw") {
            path("M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8")
            path("M3 3v5h5")
        }
    }

    /** `rotate-ccw-clock` */
    val RotateCcwClock: ImageVector by lazy {
        lucide("RotateCcwClock") {
            path("M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8")
            path("M3 3v5h5")
            path("M12 7v5l4 2")
        }
    }

    /** `search` */
    val Search: ImageVector by lazy {
        lucide("Search") {
            path("m21 21-4.34-4.34")
            path("M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z")
        }
    }

    /** `send` */
    val Send: ImageVector by lazy {
        lucide("Send") {
            path("M14.536 21.686a.5.5 0 0 0 .937-.024l6.5-19a.496.496 0 0 0-.635-.635l-19 6.5a.5.5 0 0 0-.024.937l7.93 3.18a2 2 0 0 1 1.112 1.11z")
            path("m21.854 2.147-10.94 10.939")
        }
    }

    /** `server` */
    val Server: ImageVector by lazy {
        lucide("Server") {
            path("M4 2h16a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2z")
            path("M4 14h16a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2z")
            path("M6 6L6.01 6")
            path("M6 18L6.01 18")
        }
    }

    /** `settings` */
    val Settings: ImageVector by lazy {
        lucide("Settings") {
            path("M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915")
            path("M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
        }
    }

    /** `settings-2` */
    val Settings2: ImageVector by lazy {
        lucide("Settings2") {
            path("M14 17H5")
            path("M19 7h-9")
            path("M14 17a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
            path("M4 7a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
        }
    }

    /** `share` */
    val Share: ImageVector by lazy {
        lucide("Share") {
            path("M12 2v13")
            path("m16 6-4-4-4 4")
            path("M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8")
        }
    }

    /** `shield-check` */
    val ShieldCheck: ImageVector by lazy {
        lucide("ShieldCheck") {
            path("M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z")
            path("m9 12 2 2 4-4")
        }
    }

    /** `shield-exclamation-point` */
    val ShieldExclamationPoint: ImageVector by lazy {
        lucide("ShieldExclamationPoint") {
            path("M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z")
            path("M12 8v4")
            path("M12 16h.01")
        }
    }

    /** `sliders-horizontal` */
    val SlidersHorizontal: ImageVector by lazy {
        lucide("SlidersHorizontal") {
            path("M10 5H3")
            path("M12 19H3")
            path("M14 3v4")
            path("M16 17v4")
            path("M21 12h-9")
            path("M21 19h-5")
            path("M21 5h-7")
            path("M8 10v4")
            path("M8 12H3")
        }
    }

    /** `square` */
    val Square: ImageVector by lazy {
        lucide("Square") {
            path("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
        }
    }

    /** `square-terminal` */
    val SquareTerminal: ImageVector by lazy {
        lucide("SquareTerminal") {
            path("m7 11 2-2-2-2")
            path("M11 13h4")
            path("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z")
        }
    }

    /** `tag` */
    val Tag: ImageVector by lazy {
        lucide("Tag") {
            path("M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z")
            path("M7 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", filled = true)
        }
    }

    /** `text-wrap` */
    val TextWrap: ImageVector by lazy {
        lucide("TextWrap") {
            path("m16 16-3 3 3 3")
            path("M3 12h14.5a1 1 0 0 1 0 7H13")
            path("M3 19h6")
            path("M3 5h18")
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

    /** `triangle-exclamation-point` */
    val TriangleExclamationPoint: ImageVector by lazy {
        lucide("TriangleExclamationPoint") {
            path("m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3")
            path("M12 9v4")
            path("M12 17h.01")
        }
    }

    /** `type` */
    val Type: ImageVector by lazy {
        lucide("Type") {
            path("M12 4v16")
            path("M4 7V5a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v2")
            path("M9 20h6")
        }
    }

    /** `workflow` */
    val Workflow: ImageVector by lazy {
        lucide("Workflow") {
            path("M5 3h4a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-4a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2z")
            path("M7 11v4a2 2 0 0 0 2 2h4")
            path("M15 13h4a2 2 0 0 1 2 2v4a2 2 0 0 1 -2 2h-4a2 2 0 0 1 -2 -2v-4a2 2 0 0 1 2 -2z")
        }
    }

    /** `wrench` */
    val Wrench: ImageVector by lazy {
        lucide("Wrench") {
            path("M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.106-3.105c.32-.322.863-.22.983.218a6 6 0 0 1-8.259 7.057l-7.91 7.91a1 1 0 0 1-2.999-3l7.91-7.91a6 6 0 0 1 7.057-8.259c.438.12.54.662.219.984z")
        }
    }

    /** `x` */
    val X: ImageVector by lazy {
        lucide("X") {
            path("M18 6 6 18")
            path("m6 6 12 12")
        }
    }

    /** `zap` */
    val Zap: ImageVector by lazy {
        lucide("Zap") {
            path("M15.914 4a1.5 1.5 0 00-2.474-1.561l-9 9A1.5 1.5 0 005.5 14h4.002a.5.5 0 01.471.666L8.086 20a1.5 1.5 0 002.475 1.56l9-9A1.5 1.5 0 0018.5 10h-3.997a.5.5 0 01-.472-.667z")
        }
    }

    /** `zoom-in` */
    val ZoomIn: ImageVector by lazy {
        lucide("ZoomIn") {
            path("M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z")
            path("M21 21L16.65 16.65")
            path("M11 8L11 14")
            path("M8 11L14 11")
        }
    }
}
