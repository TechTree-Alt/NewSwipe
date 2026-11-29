#!/usr/bin/env python3
"""앱에 넣을 사전·이모지 파일을 작게 다시 담는다 (APK 크기를 줄이려고). 내용은 그대로다.

  python3 dict/build/pack_assets.py out_base/dict_ko.bin app/src/main/assets/dict_ko.bin
  python3 dict/build/pack_assets.py out_base/dict_ko_next.bin app/src/main/assets/dict_ko_next.bin
  python3 dict/build/pack_assets.py out_en/dict_en.bin app/src/main/assets/dict_en.bin

입력 형식을 보고 고른다:
  NSD1 (단어 사전)       → NSD2: 같은 단어·점수를 열마다 모아 둔다 (공통 접두사 길이들, 꼬리 길이들, 점수들, 꼬리 글자들)
  NSD2 (이미 담은 사전)  → NSD2: 다시 담는다 (글자 배치를 바꿀 때. 내용은 그대로다)
  이모지 목록            → 다시 담는다 (emoji_columns, 내용은 그대로다)
  NSN1 (다음 단어 사전)  → NSN3: 같은 값을 열마다 모아 둔다 (앞 단어 번호 차이들, 다음 단어 수들, λ들, 다음 단어 번호들, P들)
                           (NSN2·NSN3를 주면 다시 담는다)
같은 종류의 값끼리 붙어 있어야 deflate가 잘 줄인다. 그 결과를 zlib(가능하면 zopfli: 같은 deflate 형식으로 5%쯤 더 작다)으로
압축해 쓴다. APK는 .bin 파일을 다시 압축하지 않고(app/build.gradle.kts의 noCompress), 앱은 zlib 머리를 보면 풀어 읽는다
(WordDictionary.open). 사전 팩에는 예전 형식(NSD1·NSN1, 압축 없음)을 그대로 넣는다: 예전 앱도 읽어야 해서.
이모지 목록은 tools/generate_emoji_data.py가 emoji_columns()로 담는다.
"""
import struct
import sys
import zlib


def compress(data):
    try:
        import zopfli.zlib
        return zopfli.zlib.compress(bytes(data), numiterations=100)
    except ImportError:   # pip install zopfli 이 없으면 조금 더 큰 zlib
        print('zopfli가 없어 zlib -9로 압축한다 (pip install zopfli)', file=sys.stderr)
        return zlib.compress(bytes(data), 9)


def varint(n, out):
    while n >= 0x80:
        out.append(n & 0x7F | 0x80)
        n >>= 7
    out.append(n)


def rank_chars(chars):
    """글자 배치 2: 글자를 많이 나오는 차례로 번호 매겨, 앞 k개(번호 0..k-1)는 한 바이트로, 나머지는 두 바이트
    (k + (번호-k)//256, (번호-k)%256)로 쓴다. 한글 음절은 UTF-16에서 두 바이트가 모두 흩어져 deflate가 잘 줄이지 못하는데,
    음절 1,300여 개 중 많이 쓰는 250개가 대부분이라 한 바이트가 된다. 돌려주는 것: u16 글자 종류 m | u8 k | 글자 ×m (UTF-16LE,
    번호 차례) | u32 부호 바이트 수 | 부호."""
    from collections import Counter
    cs = [chars[i] | chars[i + 1] << 8 for i in range(0, len(chars), 2)]
    order = [ch for ch, _ in sorted(Counter(cs).items(), key=lambda kv: (-kv[1], kv[0]))]
    m = len(order)
    assert m <= 0xFFFF
    k = 256
    while k > 0 and k + (max(m - k, 0) + 255) // 256 > 256:
        k -= 1
    rank = {ch: i for i, ch in enumerate(order)}
    code = bytearray()
    for ch in cs:
        r = rank[ch]
        if r < k:
            code.append(r)
        else:
            r -= k
            code += bytes((k + (r >> 8), r & 0xFF))
    table = b''.join(struct.pack('<H', ch) for ch in order)
    return struct.pack('<HB', m, k % 256) + table + struct.pack('<I', len(code)) + bytes(code)


def nsd1(data):
    """NSD2 → NSD1 (다시 담을 때): nsd2의 반대."""
    assert data[:4] == b'NSD2'
    n, c, layout = struct.unpack_from('<IIB', data, 4)
    p = 13
    if layout & 0x80:
        layout &= 0x7F
        k = data[p] or 256
        table = data[p + 1:p + 1 + 2 * k]
        codes = data[p + 1 + 2 * k:p + 1 + 2 * k + n]
        com, tail = bytes(table[2 * i] for i in codes), bytes(table[2 * i + 1] for i in codes)
        p += 1 + 2 * k + n
    else:
        com, tail = data[p:p + n], data[p + n:p + 2 * n]
        p += 2 * n
    score = data[p:p + n]
    p += n
    if layout == 0:
        chars = data[p:p + 2 * c]
    elif layout == 1:
        lo, hi = data[p:p + c], data[p + c:p + 2 * c]
        chars = bytes(b for pair in zip(lo, hi) for b in pair)
    else:
        m, k = struct.unpack_from('<HB', data, p)
        k = k or 256
        table = struct.unpack_from('<%dH' % m, data, p + 3)
        p += 3 + 2 * m
        size, = struct.unpack_from('<I', data, p)
        code = data[p + 4:p + 4 + size]
        out, q = bytearray(), 0
        while q < len(code):
            r = code[q]
            q += 1
            if r >= k:
                r = k + ((r - k) << 8) + code[q]
                q += 1
            out += struct.pack('<H', table[r])
        chars = bytes(out)
    assert len(chars) == 2 * c
    body, at = bytearray(), 0
    for i in range(n):
        body += bytes((com[i], tail[i], score[i])) + chars[at:at + 2 * tail[i]]
        at += 2 * tail[i]
    return b'NSD1' + struct.pack('<II', n, len(body)) + bytes(body)


def nsd2(data, layout=None, pairs=None):
    """NSD1 → NSD2: "NSD2" | u32 단어 수 n | u32 꼬리 글자 수 c | u8 글자 배치 | u8 공통 접두사 길이 ×n | u8 꼬리 길이 ×n
    | u8 점수 ×n | 꼬리 글자. 글자 배치 0 = UTF-16LE (글자마다 낮은 바이트, 높은 바이트), 1 = 낮은 바이트 c개 다음
    높은 바이트 c개 (높은 바이트가 거의 0인 영어), 2 = 많이 나오는 차례의 번호 (rank_chars, 한글).
    pairs면 글자 배치에 0x80을 더하고, 접두사 길이 ×n | 꼬리 길이 ×n 대신 u8 짝 수 p (0이면 256) | (접두사 길이, 꼬리 길이) ×p
    (많이 나오는 차례) | 짝 번호 ×n 을 쓴다 (두 길이는 함께 움직여 한 바이트로 모으면 더 작다).
    layout·pairs가 None이면 더 작게 압축되는 쪽을 고른다."""
    if data[:4] == b'NSD2':
        data = nsd1(data)
    assert data[:4] == b'NSD1', '단어 사전(NSD1)이 아니다'
    n, blob = struct.unpack_from('<II', data, 4)
    raw = data[12:12 + blob]
    com, tail, score, chars = bytearray(), bytearray(), bytearray(), bytearray()
    p = 0
    for _ in range(n):
        c, t, s = raw[p], raw[p + 1], raw[p + 2]
        com.append(c)
        tail.append(t)
        score.append(s)
        chars += raw[p + 3:p + 3 + 2 * t]
        p += 3 + 2 * t
    assert p == blob
    if layout is None or pairs is None:
        return min((nsd2(data, k, j) for k in (0, 1, 2) for j in (False, True)
                    if (layout is None or k == layout) and (pairs is None or j == pairs)),
                   key=lambda b: len(zlib.compress(b, 9)))
    c = len(chars) // 2
    if layout == 1:
        chars = chars[0::2] + chars[1::2]
    elif layout == 2:
        chars = rank_chars(chars)
    lengths = bytes(com + tail)
    if pairs:
        from collections import Counter
        order = [kv[0] for kv in sorted(Counter(zip(com, tail)).items(), key=lambda kv: (-kv[1], kv[0]))]
        if len(order) > 256:
            return nsd2(data, layout, False)
        at = {pr: i for i, pr in enumerate(order)}
        lengths = bytes((len(order) % 256,)) + bytes(x for pr in order for x in pr) + bytes(at[pr] for pr in zip(com, tail))
        layout |= 0x80
    return b'NSD2' + struct.pack('<IIB', n, c, layout) + lengths + bytes(score) + bytes(chars)


def nsn2(data):
    """NSN1 → NSN2: NSN1과 같은 머리 (24바이트) | varint 앞 단어 번호 차이 ×묶음 | varint 다음 단어 수 ×묶음 | u8 λ ×묶음
    | varint 묶음마다 첫 다음 단어 번호 ×묶음 | varint 나머지 다음 단어의 번호 차이 ×(쌍 - 묶음) | u8 P ×쌍."""
    assert data[:4] == b'NSN1', '다음 단어 사전(NSN1)이 아니다'
    groups, pairs = struct.unpack_from('<II', data, 16)
    p = 24

    def read():
        nonlocal p
        v = shift = 0
        while True:
            b = data[p]
            p += 1
            v |= (b & 0x7F) << shift
            shift += 7
            if b < 0x80:
                return v

    heads, counts, lam, firsts, rest = bytearray(), bytearray(), bytearray(), bytearray(), bytearray()
    for _ in range(groups):
        varint(read(), heads)
        lam.append(data[p])
        p += 1
        n = read()
        varint(n, counts)
        varint(read(), firsts)
        for _ in range(n - 1):
            varint(read(), rest)
    q = data[p:p + pairs]
    assert p + pairs == len(data)
    return b'NSN2' + data[4:24] + bytes(heads + counts + lam + firsts + rest + q)


def nsn1(data):
    """NSN2·NSN3 → NSN1 (다시 담을 때): nsn2·nsn3의 반대."""
    assert data[:4] in (b'NSN2', b'NSN3')
    groups, pairs = struct.unpack_from('<II', data, 16)
    p = 24

    def read():
        nonlocal p
        v = shift = 0
        while True:
            b = data[p]
            p += 1
            v |= (b & 0x7F) << shift
            shift += 7
            if b < 0x80:
                return v

    heads = [read() for _ in range(groups)]
    counts = [read() for _ in range(groups)]
    lam = data[p:p + groups]
    p += groups
    if data[3] == ord('2'):
        firsts = [read() for _ in range(groups)]
    else:
        firsts = [data[p + g] | data[p + groups + g] << 8 | data[p + 2 * groups + g] << 16 for g in range(groups)]
        p += 3 * groups
    rest = [[read() for _ in range(counts[g] - 1)] for g in range(groups)]
    q = data[p:]
    assert len(q) == pairs
    if data[3] == ord('3'):
        first_q, rest_q = q[:groups], q[groups:]
        q, at = bytearray(), 0
        for g in range(groups):
            q.append(first_q[g])
            q += rest_q[at:at + counts[g] - 1]
            at += counts[g] - 1
    out = bytearray(b'NSN1' + data[4:24])
    for g in range(groups):
        varint(heads[g], out)
        out.append(lam[g])
        varint(counts[g], out)
        varint(firsts[g], out)
        for x in rest[g]:
            varint(x, out)
    return bytes(out + bytes(q))


def nsn3(data):
    """NSN1 → NSN3: NSN2와 같되, 묶음마다 첫 다음 단어 번호를 u24로 바이트 자리마다 모으고 (낮은 바이트 ×묶음, 가운데 ×묶음,
    높은 ×묶음), P는 묶음마다 첫 다음 단어의 P ×묶음 | 나머지의 P ×(쌍 - 묶음)으로 나눠 둔다. NSN2보다 조금 더 작다."""
    if data[:4] != b'NSN1':
        data = nsn1(data)
    words, = struct.unpack_from('<I', data, 4)
    groups, pairs = struct.unpack_from('<II', data, 16)
    assert words < 1 << 24
    p = 24

    def read():
        nonlocal p
        v = shift = 0
        while True:
            b = data[p]
            p += 1
            v |= (b & 0x7F) << shift
            shift += 7
            if b < 0x80:
                return v

    heads, counts, lam, firsts, rest, spans = bytearray(), bytearray(), bytearray(), [], bytearray(), []
    k = 0
    for _ in range(groups):
        varint(read(), heads)
        lam.append(data[p])
        p += 1
        n = read()
        varint(n, counts)
        firsts.append(read())
        for _ in range(n - 1):
            varint(read(), rest)
        spans.append((k, n))
        k += n
    q = data[p:]
    assert k == pairs and len(q) == pairs
    first_q = bytes(q[s] for s, n in spans)
    rest_q = b''.join(q[s + 1:s + n] for s, n in spans)
    planes = bytes(f >> sh & 0xFF for sh in (0, 8, 16) for f in firsts)
    return b'NSN3' + data[4:24] + bytes(heads + counts + lam) + planes + bytes(rest) + first_q + rest_q


def skin_tones(emoji):
    """피부색 변형 다섯 개의 흔한 꼴: 첫 코드 포인트 뒤에 피부색(U+1F3FB..U+1F3FF)을 넣는다 (바로 뒤의 U+FE0F는 뺀다).
    EmojiData.skinTones와 같다. 변형이 이 꼴이면 목록에는 '*'만 적는다."""
    rest = emoji[2:] if emoji[1:2] == '\ufe0f' else emoji[1:]
    return ' '.join(emoji[0] + chr(t) + rest for t in range(0x1F3FB, 0x1F400))


def emoji_columns(header, rows):
    """이모지 목록: 머리 줄(#로 시작) 다음에 '#columns 줄 수', 그 뒤로 열마다(그룹, 이모지, 변형, 영어) 모든 줄(UTF-8,
    변형이 skin_tones 꼴이면 '*'),
    마지막으로 한국어 열의 모든 줄(줄 끝 \\n까지)을 rank_chars로 담은 것. 한국어 열은 음절이 많아 UTF-8(음절마다 3바이트)보다
    번호로 담는 쪽이 훨씬 잘 압축된다."""
    lines = [header, '#columns %d' % len(rows)]
    for col in (0, 1, 2, 4):
        lines.extend('*' if col == 2 and r[2] and r[2] == skin_tones(r[1]) else r[col] for r in rows)
    ko = ''.join(r[3] + '\n' for r in rows)
    return ('\n'.join(lines) + '\n').encode('utf-8') + rank_chars(ko.encode('utf-16-le'))


def emoji_rows(data):
    """emoji_columns의 반대 (다시 담을 때): (머리 줄, 줄들)."""
    head, rest = data.split(b'\n', 1)
    count, rest = rest.split(b'\n', 1)
    assert count.startswith(b'#columns ')
    n = int(count[9:])
    cols = {}
    for col in (0, 1, 2, 4):
        lines = []
        for _ in range(n):
            line, rest = rest.split(b'\n', 1)
            lines.append(line.decode('utf-8'))
        cols[col] = lines
    m, k = struct.unpack_from('<HB', rest)
    k = k or 256
    table = struct.unpack_from('<%dH' % m, rest, 3)
    size, = struct.unpack_from('<I', rest, 3 + 2 * m)
    code = rest[7 + 2 * m:]
    assert len(code) == size
    out, q = [], 0
    while q < size:
        r = code[q]
        q += 1
        if r >= k:
            r = k + ((r - k) << 8) + code[q]
            q += 1
        out.append(chr(table[r]))
    ko = ''.join(out).encode('utf-16-le', 'surrogatepass').decode('utf-16-le').split('\n')
    assert len(ko) == n + 1 and ko[-1] == ''
    cols[3] = ko[:n]
    cols[2] = [skin_tones(e) if v == '*' else v for e, v in zip(cols[1], cols[2])]
    return head.decode('utf-8'), [[cols[c][i] for c in range(5)] for i in range(n)]


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    with open(sys.argv[1], 'rb') as f:
        data = f.read()
    if data[:1] == b'\x78':   # 이미 담아 압축한 파일 (앱의 assets)
        data = zlib.decompress(data)
    if data[:4] in (b'NSD1', b'NSD2'):
        packed = nsd2(data)
    elif data[:1] == b'#':   # 이모지 목록 (tools/generate_emoji_data.py가 만든 것)
        packed = emoji_columns(*emoji_rows(data))
    elif data[:4] in (b'NSN1', b'NSN2', b'NSN3'):
        packed = nsn3(data)
    else:
        sys.exit('NSD1·NSD2·NSN1·이모지 목록 파일이 아니다')
    out = compress(packed)
    with open(sys.argv[2], 'wb') as f:
        f.write(out)
    print(f'{sys.argv[1]} ({len(data):,} 바이트) → {sys.argv[2]} ({len(out):,} 바이트)')


if __name__ == '__main__':
    main()
