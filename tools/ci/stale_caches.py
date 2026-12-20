# SPDX-FileCopyrightText: 2026 4rtofl
#
# SPDX-License-Identifier: MPL-2.0

"""main の CI のあと、同じ前置きの古いキャッシュを選ぶ。

GitHub Actions のキャッシュは、鍵が違えば別に残り、リポジトリの上限（10 GB）を超えると古いものから押し出される。
CI の run が読みも作りもしなかったキャッシュは、同じ前置きの新しいものに置き換わったので消す。
`gh api --paginate repos/<repo>/actions/caches` の答えを標準入力に渡すと、消すキャッシュの id を 1 行に 1 つずつ書く。

    gh api --paginate "repos/$REPO/actions/caches?ref=refs/heads/main&per_page=100" \\
      | python3 tools/ci/stale_caches.py --since "$RUN_STARTED_AT" --ref refs/heads/main

前置きは、鍵の末尾の `-<16 進の値>`（中身やコミットの hash）を除いたもの。

- setup-gradle が中身ごとに作るキャッシュ（`gradle-transforms-v2-*` など）は、job ごとに中身が違い、同じ前置きのものを
  run が幾つも読む。run が読んだか作ったものを全部残し、ほかを消す
- ほかのキャッシュ（job ごとの `gradle-home-v2|...`・`konan-*`・`robolectric-*`）は、前置きごとに 1 つあればよい。run が読んだか
  作ったもののうち、一番新しく作ったものだけを残す
- run が 1 つも読まず作らなかった前置き（ほかの workflow のもの、job が途中で止まったもの）は、消さない
"""

import argparse
import json
import re
import sys
from collections import defaultdict
from collections.abc import Iterable, Iterator
from datetime import datetime

HASH_SUFFIX = re.compile(r"^(?P<prefix>.+)-[0-9a-f]{16,}$")
# setup-gradle が中身ごとに作るキャッシュの前置き（gradle-transforms-v2 など）。
CONTENT_PREFIX = re.compile(r"^gradle-[a-z0-9-]+-v[0-9]+$")


def prefix_of(key: str) -> str | None:
    match = HASH_SUFFIX.match(key)
    return match.group("prefix") if match else None


def parse_time(value: str) -> datetime:
    return datetime.fromisoformat(value.replace("Z", "+00:00"))


def stale(entries: Iterable[dict], since: str, ref: str) -> list[dict]:
    """entries のうち、消すキャッシュ。since は CI の run が始まった時刻。"""
    start = parse_time(since)
    groups: dict[str, list[dict]] = defaultdict(list)
    for e in entries:
        prefix = prefix_of(e["key"])
        if e["ref"] == ref and prefix is not None:
            groups[prefix].append(e)

    def used(e: dict) -> bool:
        return parse_time(e["created_at"]) >= start or parse_time(e["last_accessed_at"]) >= start

    result = []
    for prefix, group in groups.items():
        kept = [e for e in group if used(e)]
        if not kept:
            continue
        if not CONTENT_PREFIX.match(prefix):
            kept = [max(kept, key=lambda e: parse_time(e["created_at"]))]
        kept_ids = {e["id"] for e in kept}
        result.extend(e for e in group if e["id"] not in kept_ids)
    return sorted(result, key=lambda e: e["id"])


def read_entries(text: str) -> Iterator[dict]:
    """API の答え（ページを続けて書いたもの）から、キャッシュを 1 つずつ取る。"""
    decoder = json.JSONDecoder()
    index = 0
    while True:
        while index < len(text) and text[index].isspace():
            index += 1
        if index >= len(text):
            return
        value, index = decoder.raw_decode(text, index)
        values = value if isinstance(value, list) else [value]
        for v in values:
            if "actions_caches" in v:
                yield from v["actions_caches"]
            else:
                yield v


def main(argv: list[str]) -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--since", required=True, help="CI の run が始まった時刻（ISO 8601）")
    parser.add_argument("--ref", required=True, help="片付ける ref（refs/heads/main）")
    args = parser.parse_args(argv)
    removed = stale(read_entries(sys.stdin.read()), since=args.since, ref=args.ref)
    for e in removed:
        print(f"消す: {e['key']}（{e['size_in_bytes'] // 1048576} MB、{e['created_at']} に作った）", file=sys.stderr)
        print(e["id"])
    print(f"{len(removed)} 個のキャッシュを消す。", file=sys.stderr)


if __name__ == "__main__":
    main(sys.argv[1:])
