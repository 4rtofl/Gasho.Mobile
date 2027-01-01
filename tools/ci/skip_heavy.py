# SPDX-FileCopyrightText: 2026 4rtofl
#
# SPDX-License-Identifier: MPL-2.0

"""PR の CI（.github/workflows/ci.yml）で、重い手順（Gradle と Xcode）を省くかを決める。

PR のマージのコミット（actions/checkout が取る HEAD）と、その 1 つめの親（main の側）を比べ、変えたファイルがすべて
下の一覧に入るときだけ `true` を、ほかは `false` を書く。引数は PR の head のコミットで、HEAD がその PR のマージであることを
確かめるのに使う。分からないときは、いつも `false`（すべて流す）にする。

    python3 tools/ci/skip_heavy.py <PR の head の SHA>

ci.yml は、main の側にあるこのファイル（`git show HEAD^1:tools/ci/skip_heavy.py`）を使う。判定を書き換えた PR が、自分の
判定で省かれないようにするため。1 つのファイルだけを取り出して動かすので、標準のもののほかは読み込まない。
"""

import argparse
import os
import subprocess
import sys

# 省いてよいファイル。Gradle と Xcode のビルドにも、省く試験にも使われないと、コードを読んで確かめたものだけを書く。
# 迷ったものは入れない。PR で走る workflow（ci.yml・build.yml）と tools/ は入れない。
# このほか、一番上のフォルダーの *.md も省いてよい（`listed`）。
FOLDERS = (
    "docs/",
    "assets/readme/",  # README の絵
    "LICENSES/",  # 読むのは reuse lint だけ（省かない）。アプリが見せるライセンスは composeResources にある
    ".github/ISSUE_TEMPLATE/",
)
FILES = {
    "REUSE.toml",  # 読むのは reuse lint だけ（省かない）
    ".github/chusai.json",
    ".github/workflows/chusai.yml",
    ".github/workflows/sub-pr-auto-merge.yml",
}


def listed(path: str) -> bool:
    return path in FILES or path.startswith(FOLDERS) or ("/" not in path and path.endswith(".md"))


def judge(paths: list[str]) -> tuple[bool, str]:
    """変えたファイル（名前を変えたものは前と後の両方）から、省くかと、そのわけ。"""
    if not paths:
        return False, "変えたファイルが無い"
    others = [p for p in paths if not listed(p)]
    if others:
        return False, f"一覧に無いファイルを変えた: {', '.join(others[:10])}{' ほか' if len(others) > 10 else ''}"
    return True, "製品のビルドと試験に使わないファイルだけを変えた"


def git(*args: str) -> str:
    return subprocess.run(["git", *args], check=True, stdout=subprocess.PIPE).stdout.decode("utf-8", "surrogateescape")


def changed_paths(head: str) -> list[str] | None:
    """HEAD が head のマージのコミットなら、1 つめの親と比べて変えたファイル。そうでなければ None。"""
    _, *parents = git("rev-list", "--parents", "-n", "1", "HEAD").split()
    if len(parents) != 2 or parents[1] != head:
        return None
    # --no-renames：名前を変えたファイルを、前の名前を消して後の名前を足したものとして、両方出す。
    names = git("diff-tree", "-r", "-z", "--name-only", "--no-renames", parents[0], "HEAD")
    return [name for name in names.split("\0") if name]


def printable(text: str) -> str:
    return text.encode("utf-8", "backslashreplace").decode("utf-8")


def main(argv: list[str]) -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("head", help="github.event.pull_request.head.sha")
    args = parser.parse_args(argv)
    try:
        paths = changed_paths(args.head)
    except (OSError, subprocess.CalledProcessError) as e:
        paths, skip, reason = None, False, f"変えたファイルを読めない（{e}）"
    else:
        skip, reason = (False, "main と PR の head のマージのコミットではない") if paths is None else judge(paths)
    text = printable(f"{'重い手順（Gradle と Xcode）を省く' if skip else 'すべての手順を流す'}。{reason}")
    print(text, file=sys.stderr)
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if skip and summary:
        with open(summary, "a", encoding="utf-8") as f:
            f.write(f"{text}\n\n" + "".join(f"- `{printable(p)}`\n" for p in paths or []))
    print("true" if skip else "false")


if __name__ == "__main__":
    main(sys.argv[1:])
