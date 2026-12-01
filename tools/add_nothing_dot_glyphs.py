#!/usr/bin/env python3
"""Nothing 모드의 점 행렬 글꼴(app/src/main/res/font/nothing_dot.ttf, Doto 일부)에 글자를 더한다.

nothing_dot.ttf는 Google Fonts의 Doto 가변 글꼴(ofl/doto/Doto[ROND,wght].ttf, OFL)을 둥근 점(ROND=100)·굵기 700으로
고정하고 대문자·숫자·몇 가지 기호만 남긴 것이다. 좁은 글자(I, 쌍점, 온점, 대괄호 등 점 세 칸 폭)는 글자 사이가 고르게
보이도록 왼쪽으로 100 옮기고 폭을 600에서 400으로 줄였다. 이 스크립트는 원본에서 같은 방식으로 글자를 꺼내 더한다.

    pip install fonttools
    python3 tools/add_nothing_dot_glyphs.py 'Doto[ROND,wght].ttf' '()'

원본: https://github.com/google/fonts/tree/main/ofl/doto
"""
import math
import sys

from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

TARGET = "app/src/main/res/font/nothing_dot.ttf"
NARROW_SHIFT = 100      # 좁은 글자를 왼쪽으로 옮기는 양
NARROW_WIDTH = 400      # 좁은 글자의 폭 (보통 글자는 600)


def main(source, chars):
    inst = instantiateVariableFont(TTFont(source), {"ROND": 100, "wght": 700})
    src_cmap, src_glyf = inst.getBestCmap(), inst["glyf"]
    font = TTFont(TARGET)
    cmap_tables = [t for t in font["cmap"].tables if t.isUnicode()]
    order = font.getGlyphOrder()
    glyf, hmtx = font["glyf"], font["hmtx"]
    for ch in chars:
        code = ord(ch)
        if code in font.getBestCmap():
            print(f"{ch!r}: 이미 있다")
            continue
        name = src_cmap[code]
        g = src_glyf[name]
        if g.isComposite():
            raise SystemExit(f"{ch!r}: 합성 글리프는 다루지 않는다")
        width, _ = inst["hmtx"][name]
        g.recalcBounds(src_glyf)
        narrow = width == 600 and g.xMax - g.xMin <= 300   # 점 세 칸 폭 (I·대괄호와 같다)
        coords = g.coordinates
        shift = NARROW_SHIFT if narrow else 0
        for i in range(len(coords)):
            x, y = coords[i]
            coords[i] = (math.floor(x + 0.5) - shift, math.floor(y + 0.5))   # 반올림 (기존 글자와 같게)
        g.recalcBounds(src_glyf)
        glyf[name] = g   # 글리프 순서(order와 같은 목록)에도 이름을 더한다
        hmtx[name] = (NARROW_WIDTH if narrow else width, g.xMin)
        for t in cmap_tables:
            t.cmap[code] = name
        print(f"{ch!r}: {name} 더함 (폭 {hmtx[name][0]})")
    font["maxp"].numGlyphs = len(order)
    font.save(TARGET)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2])
