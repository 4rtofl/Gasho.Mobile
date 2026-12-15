#!/usr/bin/env python3

# SPDX-FileCopyrightText: 2026 4rtofl
#
# SPDX-License-Identifier: MPL-2.0

"""Web と同じ lucide の絵を、Compose の ImageVector の Kotlin にする。

Web の lucide-react と同じ版の lucide-static を npm から取り、その icon-nodes.json から、icons.txt に書いた絵だけを
core/designsystem の Lucide.kt に書く。円・線・四角などは、すべて SVG の path の文字にする。

    python3 -I tools/lucide/generate.py
"""

import json
import subprocess
import sys
import tarfile
import tempfile
from pathlib import Path

# Gasho.Web の apps/web が使う lucide-react の版（package-lock.json）。Web が上げたら合わせる。
VERSION = "1.72.0"

ROOT = Path(__file__).resolve().parents[2]
NAMES = Path(__file__).with_name("icons.txt")
OUT = ROOT / "core/designsystem/src/commonMain/kotlin/gasho/core/designsystem/icon/Lucide.kt"


def num(text: str) -> float:
    return float(text)


def fmt(value: float) -> str:
    return f"{value:g}"


def rect(a: dict) -> str:
    x, y, w, h = num(a.get("x", "0")), num(a.get("y", "0")), num(a["width"]), num(a["height"])
    rx = num(a.get("rx", a.get("ry", "0")))
    ry = num(a.get("ry", a.get("rx", "0")))
    rx, ry = min(rx, w / 2), min(ry, h / 2)
    if rx == 0 or ry == 0:
        return f"M{fmt(x)} {fmt(y)}h{fmt(w)}v{fmt(h)}h{fmt(-w)}z"
    return (
        f"M{fmt(x + rx)} {fmt(y)}h{fmt(w - 2 * rx)}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(rx)} {fmt(ry)}"
        f"v{fmt(h - 2 * ry)}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(-rx)} {fmt(ry)}"
        f"h{fmt(-(w - 2 * rx))}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(-rx)} {fmt(-ry)}"
        f"v{fmt(-(h - 2 * ry))}a{fmt(rx)} {fmt(ry)} 0 0 1 {fmt(rx)} {fmt(-ry)}z"
    )


def ellipse(cx: float, cy: float, rx: float, ry: float) -> str:
    return (
        f"M{fmt(cx - rx)} {fmt(cy)}a{fmt(rx)} {fmt(ry)} 0 1 0 {fmt(2 * rx)} 0"
        f"a{fmt(rx)} {fmt(ry)} 0 1 0 {fmt(-2 * rx)} 0z"
    )


def points(text: str) -> list[str]:
    values = text.replace(",", " ").split()
    return [f"{values[i]} {values[i + 1]}" for i in range(0, len(values), 2)]


def to_path(kind: str, a: dict) -> str:
    if kind == "path":
        return a["d"]
    if kind == "circle":
        r = num(a["r"])
        return ellipse(num(a["cx"]), num(a["cy"]), r, r)
    if kind == "ellipse":
        return ellipse(num(a["cx"]), num(a["cy"]), num(a["rx"]), num(a["ry"]))
    if kind == "line":
        return f"M{a['x1']} {a['y1']}L{a['x2']} {a['y2']}"
    if kind == "polyline":
        p = points(a["points"])
        return "M" + "L".join(p)
    if kind == "polygon":
        p = points(a["points"])
        return "M" + "L".join(p) + "z"
    if kind == "rect":
        return rect(a)
    raise SystemExit(f"知らない形です: {kind}")


def pascal(name: str) -> str:
    return "".join(part[:1].upper() + part[1:] for part in name.split("-"))


def fetch_nodes(work: Path) -> dict:
    subprocess.run(["npm", "pack", f"lucide-static@{VERSION}", "--silent"], cwd=work, check=True, stdout=subprocess.DEVNULL)
    with tarfile.open(work / f"lucide-static-{VERSION}.tgz") as tar:
        member = tar.getmember("package/icon-nodes.json")
        data = tar.extractfile(member)
        assert data is not None
        return json.load(data)


def entry(line: str) -> tuple[str, float | None]:
    """icons.txt の 1 行: `bell`（太さ 2）か `bell@2.5`（Web が strokeWidth を変えて使う絵）。"""
    name, _, width = line.partition("@")
    return name, (float(width) if width else None)


def prop(name: str, width: float | None) -> str:
    return pascal(name) if width is None else f"{pascal(name)}Stroke{fmt(width).replace('.', '_')}"


def main() -> None:
    entries = sorted({entry(line.strip()) for line in NAMES.read_text().splitlines() if line.strip() and not line.startswith("#")}, key=lambda e: (e[0], e[1] or 0))
    with tempfile.TemporaryDirectory() as tmp:
        nodes = fetch_nodes(Path(tmp))
    lines = [
        "// tools/lucide/generate.py が作る。手で直さず、tools/lucide/icons.txt に名前を足して流し直す。",
        "package gasho.core.designsystem.icon",
        "",
        "import androidx.compose.ui.graphics.vector.ImageVector",
        "",
        "/**",
        f" * Web と同じ絵（lucide {VERSION}。Web の lucide-react と同じ版）。名前は lucide の名前を PascalCase にしたもの。",
        " * ライセンスは ISC（composeResources/files/licenses/lucide_isc.txt）。",
        " */",
        "object Lucide {",
    ]
    for name, width in entries:
        if name not in nodes:
            raise SystemExit(f"lucide {VERSION} に {name} がありません")
        lines.append(f"    /** `{name}`" + ("" if width is None else f"（線の太さ {fmt(width)}）") + " */")
        lines.append(f"    val {prop(name, width)}: ImageVector by lazy {{")
        stroke = "" if width is None else f", strokeWidth = {fmt(width)}f"
        lines.append(f'        lucide("{prop(name, width)}"{stroke}) {{')
        for kind, attrs in nodes[name]:
            filled = ", filled = true" if attrs.get("fill") == "currentColor" else ""
            lines.append(f'            path("{to_path(kind, attrs)}"{filled})')
        lines.append("        }")
        lines.append("    }")
        lines.append("")
    if lines[-1] == "":
        lines.pop()
    lines.append("}")
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text("\n".join(lines) + "\n")
    print(f"{OUT.relative_to(ROOT)} に {len(entries)} 個の絵を書きました", file=sys.stderr)


if __name__ == "__main__":
    main()
