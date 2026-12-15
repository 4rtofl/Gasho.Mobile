// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.pair

/**
 * 起動の表示と登録の画面の文言。Web（`App.tsx`・`views/pair.tsx`）の文をそのまま使い、
 * 「このブラウザ」を「この端末」にした所と、足した所（Gasho サーバーの URL、接続先を変える）は docs/screens.md に書く。
 */
internal object PairText {
    const val CHECKING = "読み込み中…"
    const val UNREACHABLE = "Gasho サーバーにつながりません。再試行しています…"
    const val CHANGE_SERVER = "接続先を変える"

    const val TITLE = "この端末を登録する"
    const val DESCRIPTION = "Gasho を使うには、登録コードでこの端末を登録します。"
    const val SERVER = "Gasho サーバーの URL"

    /** gasho-hub の `pair` が出す `http://<this server>:7740` の形にした例（Tailscale の IP）。 */
    const val SERVER_PLACEHOLDER = "http://100.64.0.1:7740"
    const val BAD_SERVER = "Gasho サーバーの URL が正しくありません。"
    const val CODE = "登録コード"
    const val CODE_PLACEHOLDER = "ABCD-2345"
    const val NAME = "この端末の名前"

    /** 端末の名前の長さの上限（Web の `maxLength={60}`）。 */
    const val NAME_MAX = 60
    const val SUBMIT = "登録する"
    const val SUBMITTING = "登録しています…"

    const val HELP = "登録コードは、次のどちらかで発行します。コードは10分間有効で、1回だけ使えます。"
    const val HELP_HUB_BEFORE = "Gasho サーバーで "
    const val HELP_HUB_COMMAND = "npm run hub:pair"
    const val HELP_HUB_AFTER = " を実行する"
    const val HELP_DEVICES = "登録済みの端末で、Gasho の「端末」画面を開く"
}
