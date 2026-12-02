#!/usr/bin/env python3
"""Repaint k3d's tool icon sheets from Meshcraft's vector atlas.

Keeps assets/icons.mapping.csv (names and cell coordinates) unchanged, so the app code
needs no change. For every named cell that has a tile in assets/icons.meshcraft.svg the
cell is replaced by that tile; cells without a Meshcraft tile (and 'undef_*' placeholders)
keep their existing pixels, so k3d's own icon stays wherever Meshcraft has none.

Source atlas: ../meshcraft/assets/tool-icons/icons.svg (copied to assets/icons.meshcraft.svg).
Requires: cairosvg, Pillow.   Usage: python3 scripts/port_meshcraft_icons.py [--check]
"""
import csv, io, re, sys, xml.etree.ElementTree as ET
from pathlib import Path
import cairosvg
from PIL import Image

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


def main(check=False):
    tiles = load_tiles()
    rows = list(csv.DictReader(open(ASSETS / "icons.mapping.csv"), delimiter="|"))
    replaced = kept = 0
    for size, sheet_name in SHEETS.items():
        sheet = Image.open(ASSETS / sheet_name).convert("RGBA")
        suffix = "" if size == 32 else f"_{size}"
        replaced = kept = 0
        for r in rows:
            name = r["name"]
            if name.startswith("undef") or name not in tiles:
                kept += 1
                continue
            x, y = int(r[f"start_x{suffix}"]), int(r[f"start_y{suffix}"])
            sheet.paste(TILE_BG, (x, y, x + size, y + size))
            sheet.alpha_composite(render(tiles[name], size), (x, y))
            replaced += 1
        if not check:
            sheet.save(ASSETS / sheet_name, optimize=True)
        print(f"{sheet_name}: {replaced} tiles from Meshcraft, {kept} kept")


if __name__ == "__main__":
    main("--check" in sys.argv)
