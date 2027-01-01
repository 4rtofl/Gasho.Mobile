# SPDX-FileCopyrightText: 2026 4rtofl
#
# SPDX-License-Identifier: MPL-2.0

"""CI の `iOS のテストとビルド` で、iOS のアプリをシミュレーター向けにビルドするかを決める。

main への push と手で動かす run では、いつもビルドする。PR では、iOS のアプリのビルドが落ちうるファイルを変えたときだけ
ビルドする。PR で変えたファイルを 1 行に 1 つずつ標準入力に渡すと、`true` か `false` を書く。

    git diff --name-only HEAD^1 HEAD | python3 tools/ci/ios_app_build.py pull_request

共通のテスト（`iosSimulatorArm64Test`）は、重い手順を省く PR（skip_heavy.py）のほかでは、いつも流す。テストの実行ファイルを作るとき、すべてのモジュールの
iosMain をコンパイルしてリンクするので、Kotlin のコードの間違いはそこで見つかる。テストで見つからないのは、次の 3 つ。

- Swift のコードと Xcode のプロジェクト（app/ios）
- アプリが読み込む framework（app/shared の、Swift から見える API と framework の設定）
- 部品と Gradle の設定。framework は static なので、部品が要るシステムのライブラリは、Xcode が最後にリンクするときに要る
"""

import argparse
import fnmatch
import sys
from collections.abc import Iterable

# アプリのビルドが要るファイル。`*` は `/` もまたぐ。
APP_PATHS = [
    "app/ios/*",
    "app/shared/build.gradle.kts",
    "app/shared/src/commonMain/*",
    "app/shared/src/ios*Main/*",
    "app/shared/src/apple*Main/*",
    "app/shared/src/native*Main/*",
    "*.gradle.kts",
    "build-logic/*",
    "gradle/*",
    "gradle.properties",
    "gradlew",
    ".github/workflows/ci.yml",
    "tools/ci/ios_app_build.py",
]

# 変えたファイルで決める event。ほかの event（main への push・手で動かす run）では、いつもビルドする。
PATH_EVENTS = {"pull_request"}


def app_paths(paths: Iterable[str]) -> list[str]:
    """paths のうち、アプリのビルドが要るファイル。"""
    return [p for p in (p.strip() for p in paths) if p and any(fnmatch.fnmatchcase(p, pattern) for pattern in APP_PATHS)]


def needs_app_build(event: str, paths: Iterable[str]) -> bool:
    if event not in PATH_EVENTS:
        return True
    return bool(app_paths(paths))


def main(argv: list[str]) -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("event", help="github.event_name")
    args = parser.parse_args(argv)
    if args.event not in PATH_EVENTS:
        print(f"{args.event} の run なので、アプリをビルドする。", file=sys.stderr)
        print("true")
        return
    matched = app_paths(sys.stdin)
    if matched:
        print("アプリのビルドが要るファイルを変えたので、アプリをビルドする:", file=sys.stderr)
        for path in matched:
            print(f"  {path}", file=sys.stderr)
    else:
        print("アプリのビルドが要るファイルを変えていないので、アプリをビルドしない。", file=sys.stderr)
    print("true" if matched else "false")


if __name__ == "__main__":
    main(sys.argv[1:])
