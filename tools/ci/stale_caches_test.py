# SPDX-FileCopyrightText: 2026 4rtofl
#
# SPDX-License-Identifier: MPL-2.0

"""stale_caches.py（main の CI のあと、同じ前置きの古いキャッシュを選ぶ）の試験。

    python3 -m unittest discover -s tools/ci -p '*_test.py'
"""

import io
import json
import unittest
from contextlib import redirect_stderr, redirect_stdout
from unittest import mock

import stale_caches

# main の CI の run が始まった時刻。これより後に作ったか読んだキャッシュは、その run が使ったもの。
SINCE = "2026-12-20T08:20:04Z"
BEFORE = "2026-12-19T09:08:07.060201Z"
DURING = "2026-12-20T08:25:54.897117Z"

SHA_OLD = "cfed6a087ab3b4a620580c305f895df70c9c4161"
SHA_NEW = "7243e4660bcdd24bbee94b2fc3b41ea557122ee1"
HOME_IOS = "gradle-home-v2|macOS-ARM64|ios[b8a35c2f917259958c9abe8f2ff1b5ff]"
HOME_DESKTOP = "gradle-home-v2|Linux-X64|desktop[b8a35c2f917259958c9abe8f2ff1b5ff]"


def entry(id: int, key: str, created: str, accessed: str, ref: str = "refs/heads/main") -> dict:
    return {"id": id, "key": key, "ref": ref, "created_at": created, "last_accessed_at": accessed, "size_in_bytes": 1}


def stale_ids(entries: list[dict]) -> set[int]:
    return {e["id"] for e in stale_caches.stale(entries, since=SINCE, ref="refs/heads/main")}


class StaleTest(unittest.TestCase):
    def test_run_が読みも作りもしなかった同じ前置きのキャッシュを消す(self) -> None:
        entries = [
            entry(1, "gradle-transforms-v2-9db1cbd5fadc241afd0091becfb77a52", BEFORE, DURING),
            entry(2, "gradle-transforms-v2-f344f6db5453d683c9decd0c3434eb54", BEFORE, BEFORE),
            entry(3, "gradle-dependencies-v2-cff7f80cf5483d06906a7a08859e7cbc", BEFORE, DURING),
            entry(4, "gradle-dependencies-v2-548312129ef7253f1ad549eb49022be5", BEFORE, BEFORE),
            entry(5, "konan-macOS-7da38d098123c919bad79eb9bc3557138778f623db07309d7b02ac76a87db855", BEFORE, DURING),
            entry(6, "konan-macOS-0000000000000000000000000000000000000000000000000000000000000000", BEFORE, BEFORE),
            entry(7, "robolectric-7da38d098123c919bad79eb9bc3557138778f623db07309d7b02ac76a87db855", BEFORE, DURING),
            entry(8, "robolectric-1111111111111111111111111111111111111111111111111111111111111111", BEFORE, BEFORE),
        ]
        self.assertEqual(stale_ids(entries), {2, 4, 6, 8})

    def test_ジョブごとに作る中身のキャッシュは_run_が読んだものを全部残す(self) -> None:
        # setup-gradle は、デスクトップ・Android・iOS の job で、中身の違う gradle-transforms-v2-* をそれぞれ読む。
        entries = [
            entry(1, "gradle-transforms-v2-9db1cbd5fadc241afd0091becfb77a52", BEFORE, DURING),
            entry(2, "gradle-transforms-v2-63a96dab64e204f5e2d5d2640af71054", BEFORE, DURING),
            entry(3, "gradle-transforms-v2-2e165f5355c94ed34d1f3754eae574f0", DURING, DURING),
            entry(4, "gradle-transforms-v2-1fbdc1299e1e6174db475cd14bdc837b", BEFORE, BEFORE),
        ]
        self.assertEqual(stale_ids(entries), {4})

    def test_コミットごとのキャッシュは_run_が作った一番新しいものだけを残す(self) -> None:
        # setup-gradle は、前のコミットの gradle-home-v2 を読んで、今のコミットのものを作る。読んだ方も古い。
        entries = [
            entry(1, f"{HOME_IOS}-{SHA_NEW}", DURING, DURING),
            entry(2, f"{HOME_IOS}-{SHA_OLD}", BEFORE, DURING),
            entry(3, f"{HOME_IOS}-1763c17dbffd1287bc00cb855be38541f5c160df", BEFORE, BEFORE),
            entry(4, f"{HOME_DESKTOP}-{SHA_NEW}", DURING, DURING),
            entry(5, f"{HOME_DESKTOP}-{SHA_OLD}", BEFORE, DURING),
        ]
        self.assertEqual(stale_ids(entries), {2, 3, 5})

    def test_Kotlin_Native_の道具を作り直したら前のものを消す(self) -> None:
        # libs.versions.toml が変わると、前のものを restore-keys で読み、新しいものを作る。
        entries = [
            entry(1, "konan-macOS-7da38d098123c919bad79eb9bc3557138778f623db07309d7b02ac76a87db855", BEFORE, DURING),
            entry(2, "konan-macOS-2222222222222222222222222222222222222222222222222222222222222222", DURING, DURING),
        ]
        self.assertEqual(stale_ids(entries), {1})

    def test_run_が使わなかった前置きのキャッシュは残す(self) -> None:
        # ほかの workflow（build.yml）のキャッシュや、job が途中で止まって読まなかったもの。
        entries = [
            entry(1, "gradle-home-v2|Linux-X64|build[27df40b80d25f4e0c5be504ed712742e]-92c3949106d0987df83afdf0319ca8643dcef15e", BEFORE, BEFORE),
            entry(2, "konan-macOS-7da38d098123c919bad79eb9bc3557138778f623db07309d7b02ac76a87db855", BEFORE, BEFORE),
            entry(3, "konan-macOS-2222222222222222222222222222222222222222222222222222222222222222", BEFORE, BEFORE),
        ]
        self.assertEqual(stale_ids(entries), set())

    def test_main_でない_ref_のキャッシュは見ない(self) -> None:
        entries = [
            entry(1, "konan-macOS-7da38d098123c919bad79eb9bc3557138778f623db07309d7b02ac76a87db855", BEFORE, DURING),
            entry(2, "konan-macOS-7da38d098123c919bad79eb9bc3557138778f623db07309d7b02ac76a87db855", BEFORE, BEFORE, ref="refs/pull/54/merge"),
            entry(3, "node-cache-Linux-x64-npm-39d4bfc726d507210ce06813018e1c02350ff47334c80ed1cabce1ca227480ce", BEFORE, BEFORE, ref="refs/pull/94/merge"),
        ]
        self.assertEqual(stale_ids(entries), set())

    def test_前置きの後ろに値の無いキャッシュは消さない(self) -> None:
        entries = [entry(1, "plain", BEFORE, BEFORE), entry(2, "plain-cache", BEFORE, DURING)]
        self.assertEqual(stale_ids(entries), set())


class MainTest(unittest.TestCase):
    def test_API_の答えを読み_消すキャッシュの_id_を書く(self) -> None:
        # gh api --paginate は、ページごとの答えを続けて書く。
        pages = [
            {"total_count": 2, "actions_caches": [entry(1, "gradle-transforms-v2-9db1cbd5fadc241afd0091becfb77a52", BEFORE, DURING)]},
            {"total_count": 2, "actions_caches": [entry(2, "gradle-transforms-v2-f344f6db5453d683c9decd0c3434eb54", BEFORE, BEFORE)]},
        ]
        stdin = "".join(json.dumps(page) for page in pages)
        out, err = io.StringIO(), io.StringIO()
        with mock.patch("sys.stdin", io.StringIO(stdin)), redirect_stdout(out), redirect_stderr(err):
            stale_caches.main(["--since", SINCE, "--ref", "refs/heads/main"])
        self.assertEqual(out.getvalue(), "2\n")
        self.assertIn("gradle-transforms-v2-f344f6db5453d683c9decd0c3434eb54", err.getvalue())


if __name__ == "__main__":
    unittest.main()
