#!/usr/bin/env python3
"""Nothing 모드의 화면 제목 글꼴(app/src/main/res/font/nothing_serif.ttf)을 만든다.

Nothing이 제목에 쓰는 NType 82는 앱에 넣을 수 없어서, 글자 모양(공 모양 끝, g·y·Q·&·숫자)이 가장 가까운
Old Standard TT (SIL OFL 1.1, Google Fonts 저장소 ofl/oldstandardtt/OldStandard-Regular.ttf)를 고쳐 쓴다.

1. Space Grotesk 부분집합(nothing_grotesk.ttf)과 같은 글자만 남기고 힌팅을 뺀다.
2. 획을 STRENGTH/1000 em 굵게 한다 (FreeType FT_Outline_Embolden). 원래는 가는 획이 너무 가늘어 NType 82보다
   대비가 높고 가벼워 보인다. 곡선 점은 그대로 옮기므로 곡선이 유지된다.
3. 글자 사이를 TRACK/1000 em 좁히고 낱말 사이(공백)를 SPACE로 줄인다 (NType 82는 글자 사이가 아주 좁다).
   코드의 자간(-0.02em)은 따로 준다.
4. lineGap을 0으로 한다.

필요한 것: pip install fonttools freetype-py
사용: python3 tools/generate_nothing_serif.py OldStandard-Regular.ttf
"""
import ctypes
import os
import sys

import freetype
from fontTools import subset
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont

STRENGTH = 10
TRACK = 15
SPACE = 180

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FONT_DIR = os.path.join(ROOT, "app", "src", "main", "res", "font")


def main(src):
    out = os.path.join(FONT_DIR, "nothing_serif.ttf")
    tmp = out + ".tmp"
    f = TTFont(src)
    cps = set(TTFont(os.path.join(FONT_DIR, "nothing_grotesk.ttf")).getBestCmap())
    opt = subset.Options()
    opt.hinting = False
    opt.name_IDs = ["*"]
    opt.name_languages = ["*"]
    opt.layout_features = ["kern", "liga", "calt", "ccmp", "locl", "mark", "mkmk"]
    sub = subset.Subsetter(opt)
    sub.populate(unicodes=cps)
    sub.subset(f)
    f.save(tmp)

    f = TTFont(tmp)
    face = freetype.Face(tmp)
    glyf, hmtx = f["glyf"], f["hmtx"]
    cmap = f.getBestCmap()
    spaces = {cmap[cp] for cp in (0x20, 0xA0) if cp in cmap}
    half, shift = STRENGTH // 2, TRACK // 2
    for gid, name in enumerate(f.getGlyphOrder()):
        g = glyf[name]
        aw, lsb = hmtx[name]
        if name in spaces:
            hmtx[name] = (SPACE, 0)
            continue
        if g.isComposite() or g.numberOfContours <= 0:
            hmtx[name] = (aw + STRENGTH - TRACK if aw else 0, lsb)
            continue
        face.load_glyph(gid, freetype.FT_LOAD_NO_SCALE | freetype.FT_LOAD_NO_HINTING)
        ol = face.glyph.outline
        freetype.FT_Outline_Embolden(ctypes.byref(ol._FT_Outline), STRENGTH)
        pts, tags = ol.points, ol.tags
        pen = TTGlyphPen(None)
        start = 0
        for end in ol.contours:
            # 굵어진 만큼(양쪽 STRENGTH/2) 오른쪽·위로 옮기고, 좁힌 글자 사이의 절반만큼 왼쪽으로 옮긴다
            cp = [(pts[i][0] + half - shift, pts[i][1] + half) for i in range(start, end + 1)]
            on = [bool(tags[i] & 1) for i in range(start, end + 1)]
            start = end + 1
            if not any(on):
                pen.qCurveTo(*(cp + [None]))
                pen.closePath()
                continue
            k = on.index(True)
            cp, on = cp[k:] + cp[:k], on[k:] + on[:k]
            pen.moveTo(cp[0])
            buf = []
            for p, o in list(zip(cp[1:], on[1:])) + [(cp[0], True)]:
                if not o:
                    buf.append(p)
                elif buf:
                    pen.qCurveTo(*buf, p)
                    buf = []
                else:
                    pen.lineTo(p)
            pen.closePath()
        ng = pen.glyph()
        glyf[name] = ng
        ng.recalcBounds(glyf)
        hmtx[name] = (aw + STRENGTH - TRACK, ng.xMin)
    f["OS/2"].sxHeight += STRENGTH
    f["OS/2"].sCapHeight += STRENGTH
    f["hhea"].lineGap = 0
    f["OS/2"].sTypoLineGap = 0
    for rec in f["name"].names:
        if rec.nameID in (3, 5):
            rec.string = rec.toUnicode() + "; NewSwipe: emboldened %d/1000, tighter spacing" % STRENGTH
    f.save(out)
    os.remove(tmp)
    print(out, os.path.getsize(out))


if __name__ == "__main__":
    main(sys.argv[1])
