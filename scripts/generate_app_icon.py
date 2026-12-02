#!/usr/bin/env python3
"""Regenerate every application icon from assets/appicon.svg.

The SVG only uses rect, polygon, line and circle, so it is rasterised here with a small
supersampling renderer (no Inkscape/Cairo needed). Requires Pillow.
Usage: python3 scripts/generate_app_icon.py
"""
import xml.etree.ElementTree as ET
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
def render(path, size=1024, ss=4):
    W=size*ss; k=W/512; im=Image.new('RGBA',(W,W),(0,0,0,0)); d=ImageDraw.Draw(im)
    for e in ET.parse(path).getroot():
        t=e.tag.split('}')[1]; g=e.get
        if t=='rect':
            x,y,w=float(g('x')),float(g('y')),float(g('width'))
            d.rounded_rectangle([x*k,y*k,(x+w)*k,(y+w)*k],float(g('rx'))*k,fill=g('fill'))
        elif t=='polygon':
            p=[tuple(float(v)*k for v in q.split(',')) for q in g('points').split()]
            if g('fill')!='none': d.polygon(p,fill=g('fill'))
            if g('stroke'):
                w=float(g('stroke-width'))*k; d.line(p+p[:2],fill=g('stroke'),width=round(w),joint='curve')
        elif t=='line':
            p=[(float(g('x1'))*k,float(g('y1'))*k),(float(g('x2'))*k,float(g('y2'))*k)]; w=float(g('stroke-width'))*k
            d.line(p,fill=g('stroke'),width=round(w))
            for x,y in p: d.ellipse([x-w/2,y-w/2,x+w/2,y+w/2],fill=g('stroke'))
        elif t=='circle':
            x,y,r=(float(g(a))*k for a in ('cx','cy','r')); s=float(g('stroke-width') or 0)*k
            if s: d.ellipse([x-r-s/2,y-r-s/2,x+r+s/2,y+r+s/2],fill=g('stroke')); r-=s/2
            d.ellipse([x-r,y-r,x+r,y+r],fill=g('fill'))
    return im.resize((size,size),Image.LANCZOS)


def save(im, path, size):
    path = ROOT / path
    path.parent.mkdir(parents=True, exist_ok=True)
    im.resize((size, size), Image.LANCZOS).save(path, optimize=True)


def circle_mask(im):
    s = im.width
    mask = Image.new("L", (s * 4, s * 4), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, s * 4 - 1, s * 4 - 1], fill=255)
    out = Image.new("RGBA", im.size, (0, 0, 0, 0))
    out.paste(im, (0, 0), mask.resize(im.size, Image.LANCZOS))
    return out


def main():
    master = render(ROOT / "assets/appicon.svg", 1024)
    # desktop / store / packaging PNGs
    for name, size in [("assets/appicon.png", 512), ("assets/appicon_512x512.png", 512),
                       ("assets/appicon_300x300.png", 300), ("assets/appicon_150x150.png", 150),
                       ("assets/appicon_114x114.png", 114), ("assets/appicon_71x71.png", 71),
                       ("snap/gui/icon.png", 512), ("lwjgl3/icons/logo.png", 1024),
                       ("lwjgl3/icons/icon.png", 1024)]:
        save(master, name, size)
    # Windows .ico
    sizes = [16, 24, 32, 48, 64, 128, 256]
    for name in ("lwjgl3/icons/logo.ico", "lwjgl3/icons/icon.ico"):
        master.save(ROOT / name, sizes=[(s, s) for s in sizes])
    for name, s in [("assets/appicon_64x64.ico", 64), ("assets/appicon_300x300.ico", 256),
                    ("lwjgl3/icons/appicon_64x64.ico", 64), ("lwjgl3/icons/appicon_300x300.ico", 256)]:
        master.save(ROOT / name, sizes=[(s, s)])
    # macOS .icns and iconset
    for name in ("lwjgl3/icons/logo.icns", "lwjgl3/icons/icon.icns"):
        master.save(ROOT / name, format="ICNS")
    iconset = ROOT / "lwjgl3/icons/icon.iconset"
    for f in iconset.glob("icon_*.png"):
        base, _, scale = f.stem[5:].partition("@")
        px = int(base.split("x")[0]) * (2 if scale == "2x" else 1)
        save(master, f.relative_to(ROOT), px)
    # Android launcher icons
    for d, px in [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]:
        res = f"android/src/main/res/mipmap-{d}"
        save(master, f"{res}/ic_launcher.png", px)
        circle_mask(master.resize((px, px), Image.LANCZOS)).save(ROOT / f"{res}/ic_launcher_round.png", optimize=True)


if __name__ == "__main__":
    main()
