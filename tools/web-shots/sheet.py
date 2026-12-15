# SPDX-FileCopyrightText: 2026 4rtofl
#
# SPDX-License-Identifier: MPL-2.0

# /// script
# dependencies = ["pillow"]
# ///
"""Puts PNGs side by side, scaled down, into one image: sheet.py OUT SCALE IN...  (a label under each)."""
import sys
from PIL import Image, ImageDraw
out, scale, *names = sys.argv[1:]
scale = float(scale)
ims = [Image.open(n).convert("RGB") for n in names]
ims = [i.resize((int(i.width * scale), int(i.height * scale))) for i in ims]
gap, label = 12, 22
w = sum(i.width for i in ims) + gap * (len(ims) - 1)
h = max(i.height for i in ims) + label
sheet = Image.new("RGB", (w, h), (90, 0, 90))
d = ImageDraw.Draw(sheet)
x = 0
for n, i in zip(names, ims):
    sheet.paste(i, (x, 0))
    d.text((x + 4, i.height + 4), n.rsplit("/", 1)[-1], fill=(255, 255, 255))
    x += i.width + gap
sheet.save(out)
