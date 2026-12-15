// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

import GashoShared
import SwiftUI

@main
struct GashoIOSApp: App {
    var body: some Scene {
        WindowGroup {
            ComposeView()
                // 切り欠きとホームインジケーターの分は、Compose の側で WindowInsets を見て空ける。
                .ignoresSafeArea(.all)
        }
    }
}

/// Kotlin の Compose の画面（app/shared の MainViewController）を SwiftUI に置く。
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
