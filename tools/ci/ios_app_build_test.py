# SPDX-FileCopyrightText: 2026 4rtofl
#
# SPDX-License-Identifier: MPL-2.0

"""ios_app_build.py（iOS のアプリをシミュレーター向けにビルドするかの判定）の試験。

    python3 -m unittest discover -s tools/ci -p '*_test.py'
"""

import io
import unittest
from contextlib import redirect_stderr, redirect_stdout
from unittest import mock

import ios_app_build


class NeedsAppBuildTest(unittest.TestCase):
    def test_main_への_push_と手で動かす_run_はいつもビルドする(self) -> None:
        for event in ["push", "workflow_dispatch"]:
            with self.subTest(event=event):
                self.assertTrue(ios_app_build.needs_app_build(event, []))
                self.assertTrue(ios_app_build.needs_app_build(event, ["docs/decisions.md"]))

    def test_知らない_event_ではビルドする(self) -> None:
        self.assertTrue(ios_app_build.needs_app_build("merge_group", ["docs/decisions.md"]))

    def test_iOS_のアプリの部分を変えない_PR_ではビルドしない(self) -> None:
        paths = [
            "feature/home/src/commonMain/kotlin/gasho/feature/home/HomeScreen.kt",
            "feature/home/screenshots/home.png",
            "core/client/src/iosMain/kotlin/gasho/core/client/Keychain.kt",
            "core/client/src/iosTest/kotlin/gasho/core/client/KeychainTest.kt",
            "app/shared/screenshots/session_busy.png",
            "app/shared/src/jvmMain/kotlin/gasho/app/Main.kt",
            "app/shared/src/jvmTest/kotlin/gasho/app/FrameTest.kt",
            "app/shared/src/androidMain/kotlin/gasho/app/Share.kt",
            "app/android/src/main/AndroidManifest.xml",
            "app/desktop/src/main/kotlin/gasho/desktop/Main.kt",
            "docs/decisions.md",
            "CONTRIBUTING.md",
            "AGENTS.md",
            "REUSE.toml",
            ".github/workflows/build.yml",
            "tools/clap/clap.py",
        ]
        for path in paths:
            with self.subTest(path=path):
                self.assertFalse(ios_app_build.needs_app_build("pull_request", [path]))
        self.assertFalse(ios_app_build.needs_app_build("pull_request", paths))

    def test_何も変えない_PR_ではビルドしない(self) -> None:
        self.assertFalse(ios_app_build.needs_app_build("pull_request", []))
        self.assertFalse(ios_app_build.needs_app_build("pull_request", ["", "  "]))

    def test_iOS_のアプリの部分を変える_PR_ではビルドする(self) -> None:
        paths = [
            # Swift のコードと、Xcode のプロジェクトのもと。
            "app/ios/Gasho/GashoApp.swift",
            "app/ios/project.yml",
            # アプリが読み込む framework（Swift から呼ぶ MainViewController と、framework の設定）。
            "app/shared/build.gradle.kts",
            "app/shared/src/iosMain/kotlin/gasho/app/MainViewController.kt",
            "app/shared/src/iosArm64Main/kotlin/gasho/app/Arm64.kt",
            "app/shared/src/appleMain/kotlin/gasho/app/Apple.kt",
            "app/shared/src/nativeMain/kotlin/gasho/app/Native.kt",
            "app/shared/src/commonMain/kotlin/gasho/app/App.kt",
            "app/shared/src/commonMain/composeResources/values/strings.xml",
            # 部品と Gradle の設定（framework は static で、Xcode が最後にリンクする）。
            "feature/home/build.gradle.kts",
            "core/client/build.gradle.kts",
            "build.gradle.kts",
            "settings.gradle.kts",
            "gradle.properties",
            "gradle/libs.versions.toml",
            "gradle/wrapper/gradle-wrapper.properties",
            "gradlew",
            "build-logic/build.gradle.kts",
            "build-logic/src/main/kotlin/gasho/buildlogic/GashoPlatforms.kt",
            # この判定と、iOS の job の手順。
            ".github/workflows/ci.yml",
            "tools/ci/ios_app_build.py",
        ]
        for path in paths:
            with self.subTest(path=path):
                self.assertTrue(ios_app_build.needs_app_build("pull_request", [path]))
                self.assertTrue(ios_app_build.needs_app_build("pull_request", ["docs/decisions.md", path]))


class MainTest(unittest.TestCase):
    def run_main(self, event: str, stdin: str) -> tuple[str, str]:
        out, err = io.StringIO(), io.StringIO()
        with mock.patch("sys.stdin", io.StringIO(stdin)), redirect_stdout(out), redirect_stderr(err):
            ios_app_build.main([event])
        return out.getvalue(), err.getvalue()

    def test_変えたファイルを標準入力から読み_true_か_false_を書く(self) -> None:
        out, _ = self.run_main("pull_request", "docs/decisions.md\nfeature/home/src/commonMain/kotlin/A.kt\n")
        self.assertEqual(out, "false\n")
        out, err = self.run_main("pull_request", "docs/decisions.md\napp/ios/project.yml\n")
        self.assertEqual(out, "true\n")
        self.assertIn("app/ios/project.yml", err)

    def test_PR_でないときは標準入力を読まない(self) -> None:
        out, _ = self.run_main("push", "")
        self.assertEqual(out, "true\n")

    def test_event_が無いと止まる(self) -> None:
        with redirect_stderr(io.StringIO()), self.assertRaises(SystemExit):
            ios_app_build.main([])


if __name__ == "__main__":
    unittest.main()
