#!/bin/sh

# SPDX-FileCopyrightText: 2026 4rtofl
#
# SPDX-License-Identifier: MPL-2.0

# 回ごとの画面のテストの画像と Web の見本を並べた画像を、.reference/compare/round-<回>/ に作る（commit しない）。
#   tools/compare/compare.sh <回> <画面のテストの画像のフォルダー>
# 並べる組は tools/compare/round-<回>.txt に書く。
set -eu
round=$1
shots=$2
root=$(cd "$(dirname "$0")/../.." && pwd)
out="$root/.reference/compare/round-$round"
mkdir -p "$out"
grep -v '^#' "$root/tools/compare/round-$round.txt" | while read -r app web; do
  [ -n "$app" ] || continue
  java -Djava.awt.headless=true "$root/tools/compare/SideBySide.java" "$shots/$app.png" "$root/.reference/web/$web.png" "$out/$app.png"
done
echo "$out"
