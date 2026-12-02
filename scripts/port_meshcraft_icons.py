#!/usr/bin/env python3
"""Repaint k3d's tool icon sheets.

Per icon name, in order of preference:
  1. a hand-drawn k3d tile from scripts/k3d_tool_icons.py (used where Meshcraft's tile is generic or
     shared by several different tools),
  2. the tile of the same name in assets/icons.meshcraft.svg (Meshcraft's vector atlas),
  3. the existing pixels (k3d's own icon) when neither exists. 'undef_*' placeholders are untouched.
Names in k3d_tool_icons.py that are not in assets/icons.mapping.csv are appended to it as new cells
(rows 11+), and the sheets grow accordingly. Every tile gets an opaque dark background.

Source atlas: ../meshcraft/assets/tool-icons/icons.svg (copied to assets/icons.meshcraft.svg).
Requires: cairosvg, Pillow.   Usage: python3 scripts/port_meshcraft_icons.py [--check]
"""
import csv, io, re, sys, xml.etree.ElementTree as ET
from pathlib import Path
import cairosvg
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import k3d_tool_icons

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "assets"
# Meshcraft's icons are light strokes meant for a dark workspace, but k3d's toolbar buttons are light.
# Every replaced cell therefore gets its own opaque dark background so icons stay readable.
TILE_BG = (23, 32, 43, 255)
SHEETS = {32: "icons.png", 48: "icons.48.png", 64: "icons.64.png"}
SVG_NS = "http://www.w3.org/2000/svg"
ET.register_namespace("", SVG_NS)


def load_tiles():
    tiles = {}
    for g in ET.parse(ASSETS / "icons.meshcraft.svg").getroot().iter(f"{{{SVG_NS}}}g"):
        gid = g.get("id", "")
        if gid.startswith("icon-"):
            tiles[gid[5:]] = g
    return tiles


def render(g, size):
    g = ET.fromstring(ET.tostring(g))
    g.attrib.pop("transform", None)  # tile is positioned by its cell, not by the atlas offset
    body = ET.tostring(g, encoding="unicode")
    svg = f'<svg xmlns="{SVG_NS}" width="32" height="32" viewBox="0 0 32 32">{body}</svg>'
    png = cairosvg.svg2png(bytestring=svg.encode(), output_width=size, output_height=size)
    return Image.open(io.BytesIO(png)).convert("RGBA")


def render_k3d(body, size):
    svg = (f'<svg xmlns="{SVG_NS}" width="32" height="32" viewBox="0 0 32 32">'
           f'<g stroke-width="2.25" stroke-linecap="round" stroke-linejoin="round">{body}</g></svg>')
    png = cairosvg.svg2png(bytestring=svg.encode(), output_width=size, output_height=size)
    return Image.open(io.BytesIO(png)).convert("RGBA")


def cell(index, size):
    col, row = index % 10, index // 10
    return col * size, row * size


def extend_mapping(rows, fieldnames):
    known = {r["name"] for r in rows}
    for name in k3d_tool_icons.ICONS:
        if name in known:
            continue
        i = len(rows)
        r = {"order": str(i + 1), "name": name, "line": str(i // 10 + 1), "col": str(i % 10 + 1)}
        for size, suffix in ((32, ""), (48, "_48"), (64, "_64")):
            x, y = cell(i, size)
            r.update({f"start_x{suffix}": str(x), f"end_x{suffix}": str(x + size - 1),
                      f"start_y{suffix}": str(y), f"end_y{suffix}": str(y + size - 1)})
        rows.append(r)
    return rows


def main(check=False):
    tiles = load_tiles()
    path = ASSETS / "icons.mapping.csv"
    with open(path, newline="") as f:
        reader = csv.DictReader(f, delimiter="|")
        fieldnames = reader.fieldnames
        rows = extend_mapping(list(reader), fieldnames)
    if not check:
        with open(path, "w", newline="") as f:
            w = csv.DictWriter(f, fieldnames=fieldnames, delimiter="|", lineterminator="\n")
            w.writeheader()
            w.writerows(rows)
    height_rows = (len(rows) + 9) // 10
    for size, sheet_name in SHEETS.items():
        old = Image.open(ASSETS / sheet_name).convert("RGBA")
        sheet = Image.new("RGBA", (10 * size, height_rows * size), (0, 0, 0, 0))
        sheet.alpha_composite(old.crop((0, 0, min(old.width, sheet.width), min(old.height, sheet.height))))
        suffix = "" if size == 32 else f"_{size}"
        mine = meshcraft = kept = 0
        for r in rows:
            name = r["name"]
            if name in k3d_tool_icons.ICONS:
                tile, mine = render_k3d(k3d_tool_icons.ICONS[name], size), mine + 1
            elif not name.startswith("undef") and name in tiles:
                tile, meshcraft = render(tiles[name], size), meshcraft + 1
            else:
                kept += 1
                continue
            x, y = int(r[f"start_x{suffix}"]), int(r[f"start_y{suffix}"])
            sheet.paste(TILE_BG, (x, y, x + size, y + size))
            sheet.alpha_composite(tile, (x, y))
        if not check:
            sheet.save(ASSETS / sheet_name, optimize=True)
        print(f"{sheet_name}: {mine} k3d tiles, {meshcraft} Meshcraft tiles, {kept} kept")


if __name__ == "__main__":
    main("--check" in sys.argv)
