#!/usr/bin/env python3
"""Nothing 모드의 점 행렬 제목 글꼴(app/src/main/res/font/nothing_dot.ttf)을 만든다.

원본: Doto (SIL OFL 1.1, Google Fonts 저장소 ofl/doto/Doto[ROND,wght].ttf).

1. 둥근 점(ROND 100)·굵기 700 한 가지로 고정한다.
2. 제목에 쓰는 글자만 남긴다: 대문자·숫자와 제목에 나오는 기호 (제목은 대문자로 바꿔 쓴다). 힌팅은 뺀다.
3. Doto는 모든 글자 폭이 600인 고정폭이라 점 세 줄뿐인 I·쌍점·쉼표 둘레만 벌어져 보인다. 그래서 글자마다 잉크를
   왼쪽 점 자리(x=13)에 붙이고 폭을 '잉크 폭 + 표준 글자 사이 간격(125)'으로 바꾼다. 공백은 원래 폭 그대로.

필요한 것: pip install fonttools
사용: python3 tools/generate_nothing_dot.py 'Doto[ROND,wght].ttf'
"""
import os
import sys

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

TEXT = (" %+-./0123456789:ABCDEFGHIJKLMNOPQRSTUVWXYZ[]_"   # 처음부터 있던 글자
        "!\"#&'(),;?@*·–—‘’“”…")                          # 모든 제목을 Doto로 쓸 때 제목에 나오는 기호
LEFT, GAP = 13, 125

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app", "src", "main", "res", "font", "nothing_dot.ttf")


def main(src):
    f = instantiateVariableFont(TTFont(src), {"ROND": 100, "wght": 700}, updateFontNames=False)
    opt = subset.Options()
    opt.hinting = False
    opt.name_IDs = ["*"]
    opt.name_languages = ["*"]
    opt.layout_features = []
    sub = subset.Subsetter(opt)
    sub.populate(text=TEXT)
    sub.subset(f)
    glyf, hmtx = f["glyf"], f["hmtx"]
    for name in f.getGlyphOrder():
        g = glyf[name]
        if g.isComposite():
            g.expand(glyf)   # 기호를 한 덩어리 윤곽으로 (옮길 때 부품의 위치가 어긋나지 않게)
        if g.numberOfContours <= 0:
            continue
        g.recalcBounds(glyf)
        dx = LEFT - g.xMin
        g.coordinates.translate((dx, 0))
        g.recalcBounds(glyf)
        hmtx[name] = (g.xMax - g.xMin + GAP, g.xMin)
    if "kern" in f:
        del f["kern"]
    f.save(OUT)
    print(OUT, os.path.getsize(OUT))


if __name__ == "__main__":
    main(sys.argv[1])
