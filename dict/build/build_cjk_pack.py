#!/usr/bin/env python3
"""일본어·중국어 변환 팩과 한자 팩(zip)을 만든다. 앱의 설정 > 실험실 > 추가 언어 입력 / 한자 입력에서 받거나 파일로 설치한다.
앱에는 변환 엔진만 들어 있고 사전은 이 팩으로만 받는다 (쓰지 않는 사용자의 앱 크기를 늘리지 않는다).

중국어 (jieba 사전 + pypinyin 병음, 둘 다 MIT):
  pip download --no-deps jieba==0.42.1 pypinyin==0.55.0 -d src
  python3 dict/build/build_cjk_pack.py zh out/zh-standard.zip --jieba dict.txt --pypinyin PYPINYIN_DIR \\
      --words 100000 --license-file LICENSES.txt --version 2026.11
  (PYPINYIN_DIR은 pinyin_dict.json·phrases_dict.json이 든 pypinyin 패키지 폴더)

일본어 (Mozc 공개 사전 dictionary_oss, BSD-3 + IPAdic 라이선스):
  python3 dict/build/build_cjk_pack.py ja out/ja-standard.zip --mozc mozc/src/data/dictionary_oss \\
      --words 120000 --license-file LICENSES.txt --version 2026.11

한자 (libhangul의 한자 사전 hanja.txt, BSD-3. Debian의 libhangul-data 패키지에 들어 있다):
  python3 dict/build/build_cjk_pack.py hanja out/hanja-standard.zip --libhangul hanja.txt \\
      --license-file dict/packs/hanja-standard-LICENSE.txt --version 2026.12
  한글 읽기마다 한자를 담고, 한 글자짜리는 글자 뒤에 탭과 뜻·음을 붙인다 ("可\\t옳을 가"). 순서는 원본 순서를 따르고
  dict/lists/hanja_order.txt에 적은 낱말만 앞으로 옮기거나 뺀다. 뜻이 없는 한 글자는 뒤로 모은다.

팩 형식은 app/src/main/java/.../cjk/CjkPack.java, 사전 형식은 cjk/ConversionDictionary.java의 설명을 따른다.
"""
import argparse
import glob
import hashlib
import io
import json
import math
import os
import re
import struct
import sys
import unicodedata
import zipfile

FORMAT = 1
MAGIC = b'NSC1'


def write_dict(entries, keep_order=False):
    """entries: {읽기: {글자: 비용(0~255)}} → 사전 바이트. keep_order면 비용이 같은 글자는 담은 순서대로 둔다."""
    keys = sorted(entries, key=lambda k: k.encode('utf-8'))
    kb, vb = io.BytesIO(), io.BytesIO()
    ko, vo = [0], [0]
    for k in keys:
        kb.write(k.encode('utf-8'))
        for text, cost in sorted(entries[k].items(), key=(lambda x: x[1]) if keep_order else (lambda x: (x[1], x[0]))):
            t = text.encode('utf-8')
            if not t or len(t) > 255:
                continue
            vb.write(bytes([max(0, min(255, int(cost))), len(t)]))
            vb.write(t)
        ko.append(kb.tell())
        vo.append(vb.tell())
    out = io.BytesIO()
    out.write(MAGIC)
    out.write(struct.pack('>III', len(keys), kb.tell(), vb.tell()))
    out.write(struct.pack('>%di' % len(ko), *ko))
    out.write(struct.pack('>%di' % len(vo), *vo))
    out.write(kb.getvalue())
    out.write(vb.getvalue())
    return out.getvalue()


def add(entries, key, text, cost):
    d = entries.setdefault(key, {})
    if cost < d.get(text, 1 << 30):
        d[text] = cost


# ---------------------------------------------------------------- 중국어

HAN = re.compile(r'^[\u4e00-\u9fff\u3400-\u4dbf]+$')


def toneless(s):
    # ü(u + 두 점)는 성조 부호를 지우기 전에 v로 바꾼다. 그대로 지우면 두 점도 지워져 lü가 lu가 된다.
    s = unicodedata.normalize('NFD', s.strip().lower()).replace('u\u0308', 'v')
    return ''.join(c for c in s if not unicodedata.combining(c))


def build_zh(a):
    pyc = {int(k): v for k, v in json.load(open(os.path.join(a.pypinyin, 'pinyin_dict.json'))).items()}
    phr = json.load(open(os.path.join(a.pypinyin, 'phrases_dict.json')))
    words = []
    for line in open(a.jieba, encoding='utf-8'):
        parts = line.split()
        if len(parts) >= 2 and HAN.match(parts[0]):
            words.append((parts[0], int(parts[1])))
    freq = {}
    for w, f in words:
        freq[w] = max(freq.get(w, 0), f)
    fmax = max(freq.values())

    def cost(f):   # 자주 쓸수록 작다. ln 차이 1 = 비용 12
        return min(255, round(-math.log(max(f, 1) / fmax) * 12))

    syllables = set()
    for v in pyc.values():
        for s in v.split(','):
            t = toneless(s)
            if re.fullmatch(r'[a-z]{1,6}', t) and t not in ('m', 'n', 'ng', 'hm', 'hng', 'r', 'e\u0302'):
                syllables.add(t)
    entries = {}
    # 글자: 말뭉치에 나온 글자 모두, 소리가 여럿이면 둘째 소리부터 조금 덜 앞세운다
    chars = [w for w in freq if len(w) == 1]
    for c in chars:
        readings = [toneless(s) for s in pyc.get(ord(c), '').split(',') if s]
        seen = []
        for r in readings:
            if r in syllables and r not in seen:
                seen.append(r)
        for i, r in enumerate(seen):
            add(entries, r, c, cost(freq[c]) + (15 if i else 0))
    n = 0
    for w, f in sorted(((w, f) for w, f in freq.items() if len(w) > 1), key=lambda x: -x[1]):
        if n >= a.words:
            break
        if w in phr:
            py = [toneless(p[0]) for p in phr[w]]
        else:
            py = []
            for c in w:
                v = pyc.get(ord(c))
                if not v:
                    py = None
                    break
                py.append(toneless(v.split(',')[0]))
        if not py or len(py) != len(w) or any(s not in syllables for s in py):
            continue
        add(entries, "'".join(py), w, cost(f))
        n += 1
    print(f'zh: syllables {len(syllables)}, chars {len(chars)}, words {n}, keys {len(entries)}')
    return entries, {
        'name': a.name or '중국어 표준 사전', 'license': 'MIT',
        'attribution': 'jieba (Sun Junyi, MIT) 단어·빈도, pypinyin (mozillazg, MIT) 병음',
        'description': f'간체자 글자 {len(chars):,}개와 단어 {n:,}개',
    }


# ---------------------------------------------------------------- 일본어

KANA = re.compile(r'^[\u3041-\u3096\u30fc]+$')


def kata2hira(s):
    return ''.join(chr(ord(c) - 0x60) if '\u30a1' <= c <= '\u30f6' else c for c in s)


# Mozc의 단어 비용은 품사 연결 비용과 함께 쓰도록 매겨져, 어간·접미사 같은 조각(出ん, 者, 古-)이 아주 싸다.
# 앱은 연결 비용 없이 단어 비용만 쓰므로 이런 조각은 비용을 올려 문장을 잘게 자르지 않게 한다.
FRAGMENT = ('接頭詞', '接尾', '非自立', '体言接続特殊', '仮定縮約', '文語', 'ガル接続', '未然ウ接続', '未然特殊',
            '連用ゴザイ接続', '連用デ接続', '連用ニ接続', '体言接続')
FRAGMENT_COST = 3000
FUNCTION = ('助詞', '助動詞')


def load_pos(path):
    pos = {}
    if path and os.path.isfile(path):
        for line in open(path, encoding='utf-8'):
            p = line.rstrip('\n').split(' ', 1)
            if len(p) == 2:
                pos[int(p[0])] = p[1]
    return pos


def build_ja(a):
    pos = load_pos(os.path.join(a.mozc, 'id.def'))
    if not pos:
        print('id.def가 없어 품사 보정을 하지 않습니다', file=sys.stderr)
    best = {}
    functional = set()
    for f in sorted(glob.glob(os.path.join(a.mozc, 'dictionary*.txt'))):
        for line in open(f, encoding='utf-8'):
            p = line.rstrip('\n').split('\t')
            if len(p) < 5:
                continue
            reading, c, surface = p[0], int(p[3]), p[4]
            tag = pos.get(int(p[1]), '')
            if any(f in tag for f in FRAGMENT):
                c += FRAGMENT_COST
            if not KANA.match(reading) or not surface or '\t' in surface:
                continue
            if re.search(r'[A-Za-z0-9０-９]', surface):   # 숫자·로마자 표기(2, TOKYO)는 뺀다
                continue
            k = (reading, surface)
            if surface != reading and kata2hira(surface) == reading and tag.split(',')[0] in FUNCTION:
                continue   # 조사·조동사의 가타카나 표기(デス, ゴザイマス)는 가타카나 입력 모드용이라 뺀다
            if surface == reading and tag.split(',')[0] in FUNCTION:
                functional.add(k)
            if c < best.get(k, 1 << 30):
                best[k] = c
    # 가타카나 표기는 웹에서 모은 말이 섞여 있다(ゴザイマス 등). 같은 읽기에 다른 표기가 있으면 비용을 올려
    # ラーメン처럼 가타카나로만 쓰는 말만 문장 변환에 쓰이게 한다.
    # 고르는 순위에는 넣지 않고(넣으면 ペン 같은 말이 사전에서 밀려난다) 비용에만 더한다.
    others = set(r for (r, s) in best if kata2hira(s) != r)
    extra = {k: a.katakana_penalty for k in best
             if k[1] != k[0] and kata2hira(k[1]) == k[0] and k[0] in others}
    ranked = sorted(best.items(), key=lambda x: x[1])
    # 가나 표기 단어는 가장 흔한 것(조사·어미 등)만 남긴다. 많이 넣으면 문장을 가나 조각으로 잘게 나눈다.
    kana_kept, chosen = 0, []
    for (r, s), c in ranked:
        if s == r and (r, s) not in functional:
            if kana_kept >= a.kana_words:
                continue
            kana_kept += 1
        chosen.append(((r, s), c))
        if len(chosen) >= a.words:
            break
    lo = chosen[0][1]
    hi = chosen[-1][1]
    span = max(1, hi - lo)
    entries = {}
    for (r, s), c in chosen:
        add(entries, r, s, min(255, round((c + extra.get((r, s), 0) - lo) * 250 / span)))
    print(f'ja: entries {len(chosen)}, keys {len(entries)}')
    return entries, {
        'name': a.name or '일본어 표준 사전', 'license': 'BSD-3-Clause, IPAdic',
        'attribution': 'Mozc 공개 사전 (Google, BSD-3; IPAdic, NAIST; 沖縄辞書, Public Domain)',
        'description': f'단어 {len(chosen):,}개',
    }


# ---------------------------------------------------------------- 한자

HANJA = re.compile('^[\u3400-\u4dbf\u4e00-\u9fff\uf900-\ufaff\U00020000-\U0003ffff]+$')
SYLLABLES = re.compile('^[가-힣]+$')


def fit(s, limit):
    """UTF-8로 limit 바이트를 넘지 않게 줄인다. 뜻이 여럿이면 뒤쪽 뜻부터 뺀다."""
    while len(s.encode('utf-8')) > limit:
        s = s[:s.rindex(',')].rstrip() if ',' in s else s[:-1]
    return s


CJK_CHAR = re.compile('[\u2e80-\u2fff\u3400-\u4dbf\u4e00-\u9fff\uf900-\ufaff\U00020000-\U0003ffff]')
# 원본이 가리키는 한자가 사전에 없거나 자기 자신을 가리키는 한자: 뜻을 가져올 한자.
MEANING_FROM = {('강', '繈'): '襁', ('타', '駞'): '駝'}


def own_meaning(meaning):
    """'顏과 同字, 얼굴 안'처럼 다른 한자를 가리키는 부분을 빼고 우리말 뜻만 남긴다. 없으면 빈 문자열."""
    meaning = re.sub('의 譌字$', '', meaning) if not CJK_CHAR.match(meaning) else meaning   # '비린내 소의 譌字'
    parts = [p.strip() for p in meaning.split(',')]
    return ', '.join(p for p in parts if p and not CJK_CHAR.search(p))


def meaning_of(source, reading, hanja):
    """한 글자의 뜻·음. '歌와 同字'처럼 다른 한자만 가리키면 그 한자의 뜻을 가져온다."""
    raw = source.get(reading, {}).get(hanja, '')
    meaning = own_meaning(raw)
    if meaning or not raw:
        return meaning
    ref = MEANING_FROM.get((reading, hanja)) or unicodedata.normalize('NFC', CJK_CHAR.search(raw).group())
    meaning = own_meaning(source.get(reading, {}).get(ref, ''))
    if not meaning:
        print(f'hanja: 뜻을 찾지 못해 비움: {reading} {hanja} ({raw})')
    return meaning


def build_hanja(a):
    entries, chars, words = {}, 0, 0
    source = {}
    for line in open(a.libhangul, encoding='utf-8'):
        line = line.rstrip('\n')
        if not line or line.startswith('#'):
            continue
        reading, hanja, meaning = line.split(':', 2)
        # 호환 한자(U+F900~)는 모양이 같은 보통 한자로 바꾼다: 그대로 넣으면 받는 쪽에서 검색되지 않는다.
        hanja = unicodedata.normalize('NFC', hanja)
        if not SYLLABLES.match(reading) or not HANJA.match(hanja) or len(reading) > a.max_syllables:
            continue
        if len(reading) != len(hanja):   # 읽기와 글자 수가 다른 것은 글자마다 읽는 한자어가 아니다
            continue
        source.setdefault(reading, {}).setdefault(hanja, meaning.strip())
    for line in open(a.order, encoding='utf-8'):
        f = line.split()
        if not f or f[0].startswith('#'):
            continue
        if f[1:] == ['-']:
            if source.pop(f[0], None) is None:
                print(f'hanja: 뺄 낱말이 사전에 없음: {f[0]}')
            continue
        old = source.get(f[0], {})
        for h in f[1:]:
            if len(h) != len(f[0]) or not HANJA.match(h):
                sys.exit(f'{a.order}: 읽기와 한자의 글자 수가 다릅니다: {line.strip()}')
            if h not in old:
                print(f'hanja: 사전에 없어 더함: {f[0]} {h}')
        source[f[0]] = {**{h: old.get(h, '') for h in f[1:]}, **old}
    for reading, hs in source.items():
        d = entries.setdefault(reading, {})
        if len(reading) == 1:   # 뜻이 없는 한자(드물게 쓰는 글자)는 뒤로 모은다. 그 밖에는 원본 순서 그대로.
            hs = {h: meaning_of(source, reading, h) for h in hs}
            hs = dict(sorted(hs.items(), key=lambda x: not x[1]))
        for i, (h, meaning) in enumerate(hs.items()):
            text = h
            if len(h) == 1:
                chars += 1
                if meaning:
                    text = h + '\t' + fit(meaning, 254 - len(h.encode('utf-8')))
            else:
                words += 1
            d[text] = min(i, 255)
    print(f'hanja: chars {chars}, words {words}, keys {len(entries)}')
    return entries, {
        'name': a.name or '한자 표준 사전', 'license': 'BSD-3-Clause',
        'attribution': 'libhangul 한자 사전 (Choe Hwanjin)',
        'description': f'한 글자 {chars:,}개와 2~{a.max_syllables}글자 단어 {words:,}개',
    }


def prop(v):
    return v.replace('\\', '\\\\').replace('\n', '\\n').replace('\r', '')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('lang', choices=['zh', 'ja', 'hanja'])
    ap.add_argument('out')
    ap.add_argument('--jieba')
    ap.add_argument('--pypinyin')
    ap.add_argument('--mozc')
    ap.add_argument('--libhangul', help='한자: libhangul의 hanja.txt')
    ap.add_argument('--order', default=os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'lists', 'hanja_order.txt'),
                    help='한자: 앞으로 옮길 낱말 목록')
    ap.add_argument('--max-syllables', type=int, default=5, help='한자: 담을 단어의 최대 글자 수')
    ap.add_argument('--words', type=int, default=100000)
    ap.add_argument('--kana-words', type=int, default=300, help='일본어: 남길 가나 표기 단어 수')
    ap.add_argument('--katakana-penalty', type=int, default=1000, help='일본어: 다른 표기가 있는 가타카나 표기에 더할 비용')
    ap.add_argument('--name')
    ap.add_argument('--version', default='')
    ap.add_argument('--license-file', help='데이터 라이선스 전문 (팩에 LICENSE.txt로 넣는다)')
    a = ap.parse_args()
    if a.lang == 'zh':
        if not a.jieba or not a.pypinyin:
            sys.exit('--jieba 와 --pypinyin 이 필요합니다')
        entries, meta = build_zh(a)
    elif a.lang == 'hanja':
        if not a.libhangul:
            sys.exit('--libhangul 이 필요합니다')
        entries, meta = build_hanja(a)
    else:
        if not a.mozc:
            sys.exit('--mozc 가 필요합니다')
        entries, meta = build_ja(a)
    data = write_dict(entries, keep_order=a.lang == 'hanja')
    lines = [f'format={FORMAT}', f'lang={a.lang}', f'name={prop(meta["name"])}', f'version={prop(a.version)}',
             f'description={prop(meta["description"])}', f'license={prop(meta["license"])}',
             f'attribution={prop(meta["attribution"])}', f'sha256.convert.bin={hashlib.sha256(data).hexdigest()}']
    os.makedirs(os.path.dirname(os.path.abspath(a.out)), exist_ok=True)
    with zipfile.ZipFile(a.out, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        z.writestr('manifest.properties', '\n'.join(lines) + '\n')
        z.writestr('convert.bin', data)
        if a.license_file:
            z.write(a.license_file, 'LICENSE.txt')
    print(f'wrote {a.out}: {os.path.getsize(a.out):,} bytes (convert.bin {len(data):,} bytes)')


if __name__ == '__main__':
    main()
