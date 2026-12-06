#!/usr/bin/env python3
"""테마 갤러리 관리 (.github/workflows/themes.yml이 부른다).

테마는 GitHub 이슈의 '테마 올리기' 양식(.github/ISSUE_TEMPLATE/theme.yml)으로 받는다. 이슈 본문에 든 테마 코드
(NewSwipe-Theme:...)를 앱(ThemeCode.java, SharedTheme.java)과 같은 방식으로 풀어 검사하고, 관리자가 이슈에
'테마(Themes)' 라벨을 달면 themes 브랜치의 themes.json에 싣는다. 앱은 그 파일을 raw.githubusercontent.com에서 받아
'테마 › 테마 사용자화 › 테마 갤러리'에 보인다.

    python3 tools/themes.py check BODY_FILE
        이슈 본문을 검사해 이슈에 달 댓글(마크다운)을 표준 출력에 쓴다. 테마가 잘못됐으면 종료 코드 1.
    python3 tools/themes.py publish GALLERY_DIR BODY_FILE --issue N --login LOGIN --url URL --created YYYY-MM-DD
        themes.json에 테마를 더하거나 (같은 이슈면) 바꾼다.
    python3 tools/themes.py remove GALLERY_DIR --issue N
        themes.json에서 그 이슈의 테마를 뺀다.

themes.json: {"app": "newswipe-theme-gallery", "version": 1, "updated": "...",
              "themes": [{"id", "github", "url", "name", "code"}, ...]}
"code"는 검사하며 정리한 테마 코드다 (모르는 값과 너무 긴 글은 버린다). 앱은 code·id·github만 읽는다.

표준 라이브러리만 쓴다. 이슈 본문은 누구나 쓰는 글이므로 실행하지 않고 읽기만 한다.
"""

import argparse
import base64
import datetime
import json
import os
import re
import sys
import zlib

PREFIX = "NewSwipe-Theme:"
HEADER = "newswipe-shared-theme 1"
GALLERY_APP = "newswipe-theme-gallery"
MAX_TEXT = 64 << 10
MAX_CODE = 128 << 10   # 코드 뒤로 읽어 볼 최대 글자 수 (ThemeCode.MAX_CODE)
MAX_NAME, MAX_AUTHOR, MAX_DESCRIPTION = 30, 40, 1000
MAX_VALUES = 200
THEME_KEY = re.compile(r"theme_c_[a-z0-9_]{1,40}")

README = """# NewSwipe 테마 갤러리

이 브랜치는 워크플로(.github/workflows/themes.yml)가 관리합니다. 직접 고치지 마세요.

- `themes.json`: 앱의 '테마 › 테마 사용자화 › 테마 갤러리'가 받는 목록
- 테마 올리기: https://github.com/TechTree-Alt/NewSwipe/issues/new?template=theme.yml
"""


class ThemeError(Exception):
    pass


def decode(text):
    """본문에서 테마 코드를 찾아 원래 글로 되돌린다 (ThemeCode.decode와 같은 규칙)."""
    at = text.find(PREFIX)
    if at < 0:
        raise ThemeError("테마 코드(`NewSwipe-Theme:`로 시작하는 글)를 찾지 못했습니다.")
    pieces, piece = [], []
    for c in text[at + len(PREFIX):at + len(PREFIX) + MAX_CODE]:
        if len(pieces) >= 200:
            break
        if c.isascii() and (c.isalnum() or c in "-_"):
            piece.append(c)
        elif c in "+/":
            piece.append("-" if c == "+" else "_")
        elif c == "=":
            continue
        elif c.isspace():
            if piece:
                pieces.append("".join(piece))
            piece = []
        else:
            break
    if piece:
        pieces.append("".join(piece))
    # 띄어 쓴 조각을 하나씩 이어 붙여 보며 압축이 온전히 끝나는 데까지만 쓴다 (코드 뒤에 다른 낱말이 이어져도 된다).
    data = ""
    for p in pieces:
        data += p
        if len(data) % 4 == 1:
            continue
        try:
            packed = base64.urlsafe_b64decode(data + "=" * (-len(data) % 4))
            d = zlib.decompressobj()
            raw = d.decompress(packed, MAX_TEXT + 1)
        except (ValueError, zlib.error):
            continue
        if len(raw) > MAX_TEXT:
            raise ThemeError("테마 코드가 너무 큽니다.")
        if not d.eof:
            continue
        try:
            return raw.decode("utf-8")
        except UnicodeDecodeError:
            break
    raise ThemeError("테마 코드가 손상되었거나 중간에 끊겼습니다. 앱에서 다시 복사해 처음부터 끝까지 붙여 넣어 주세요.")


def encode(text):
    return PREFIX + base64.urlsafe_b64encode(zlib.compress(text.encode("utf-8"), 9)).decode("ascii").rstrip("=")


def unescape(s):
    out, i = [], 0
    while i < len(s):
        c = s[i]
        if c == "\\" and i + 1 < len(s):
            i += 1
            out.append("\n" if s[i] == "n" else s[i])
        else:
            out.append(c)
        i += 1
    return "".join(out)


def escape(s):
    return s.replace("\\", "\\\\").replace("\n", "\\n")


def parse(text):
    """테마 글을 읽고 검사해 {"name", "author", "description", "created", "app_version", "values"}를 돌려준다."""
    lines = text.split("\n")
    if not lines or lines[0] != HEADER:
        raise ThemeError("NewSwipe 테마 코드가 아닙니다. 앱의 '테마 사용자화'에서 테마를 길게 눌러 '코드 복사'로 받은 코드를 올려 주세요.")
    meta, values = {}, {}
    for line in lines[1:]:
        k, eq, v = line.partition("=")
        if not eq or not k:
            continue
        if THEME_KEY.fullmatch(k):
            if v in ("true", "false"):
                values[k] = v == "true"
            elif re.fullmatch(r"-?\d{1,11}", v) and -2 ** 31 <= int(v) < 2 ** 31:
                values[k] = int(v)
        elif k in ("name", "author", "description", "created", "app_version"):
            meta[k] = unescape(v)
    if not values:
        raise ThemeError("코드에 테마가 없습니다.")
    if len(values) > MAX_VALUES:
        raise ThemeError("테마 값이 너무 많습니다.")

    def one_line(k, n):
        return " ".join(meta.get(k, "").split())[:n]

    t = {
        "name": one_line("name", MAX_NAME),
        "author": one_line("author", MAX_AUTHOR),
        "description": meta.get("description", "").strip()[:MAX_DESCRIPTION],
        "created": meta.get("created", "") if re.fullmatch(r"\d{4}-\d{2}-\d{2}", meta.get("created", "")) else "",
        "app_version": one_line("app_version", 30),
        "values": values,
    }
    if not t["name"]:
        raise ThemeError("테마 이름이 비어 있습니다. 앱에서 이름을 적고 다시 올려 주세요.")
    return t


def to_text(t):
    out = [HEADER]
    for k in ("name", "author", "description", "created", "app_version"):
        if t[k]:
            out.append("%s=%s" % (k, escape(t[k])))
    for k, v in t["values"].items():
        out.append("%s=%s" % (k, ("true" if v else "false") if isinstance(v, bool) else v))
    return "\n".join(out) + "\n"


def summary(t):
    lines = [
        "### 테마 확인 결과 ✅",
        "",
        "| 항목 | 내용 |",
        "| --- | --- |",
        "| 이름 | %s |" % md(t["name"]),
        "| 만든 사람 | %s |" % (md(t["author"]) or "(비어 있음: GitHub 아이디를 씁니다)"),
        "| 만든 날 | %s |" % (t["created"] or "(없음: 이슈를 연 날을 씁니다)"),
        "| 앱 버전 | %s |" % (md(t["app_version"]) or "-"),
        "",
        "**설명**",
        "",
        "> " + (md(t["description"]).replace("\n", "\n> ") or "(없음)"),
        "",
        "관리자가 확인한 뒤 `테마(Themes)` 라벨을 달면 앱의 테마 갤러리에 실립니다.",
        "테마를 고치려면 이 이슈의 코드를 새 코드로 바꿔 주세요 (실린 뒤에 고치면 관리자가 다시 승인해야 반영됩니다).",
    ]
    return "\n".join(lines)


def md(s):
    """표·인용 안에서 마크다운이 깨지거나, 사람을 부르거나, 링크·이미지(숨은 주소, 추적 이미지)가 되지 않게 한다."""
    s = s.replace("\\", "\\\\")   # 먼저: 뒤에 붙인 \ 가 아래 이스케이프를 풀지 못하게
    for c in "|[]`":
        s = s.replace(c, "\\" + c)
    return s.replace("@", "@​").replace("<", "&lt;")


def load_gallery(path):
    try:
        with open(path, encoding="utf-8") as f:
            g = json.load(f)
        if g.get("app") == GALLERY_APP and isinstance(g.get("themes"), list):
            return g
    except (OSError, ValueError):
        pass
    return {"app": GALLERY_APP, "version": 1, "themes": []}


def save_gallery(gallery_dir, g):
    g["updated"] = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    g["themes"].sort(key=lambda x: int(x.get("id", "0") or 0), reverse=True)   # 새 것부터
    with open(os.path.join(gallery_dir, "themes.json"), "w", encoding="utf-8") as f:
        json.dump(g, f, ensure_ascii=False, indent=1)
        f.write("\n")
    readme = os.path.join(gallery_dir, "README.md")
    if not os.path.exists(readme):
        with open(readme, "w", encoding="utf-8") as f:
            f.write(README)


def read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def main(argv):
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)
    c = sub.add_parser("check")
    c.add_argument("body")
    pb = sub.add_parser("publish")
    pb.add_argument("gallery_dir")
    pb.add_argument("body")
    pb.add_argument("--issue", required=True, type=int)
    pb.add_argument("--login", required=True)
    pb.add_argument("--url", required=True)
    pb.add_argument("--created", default="")
    rm = sub.add_parser("remove")
    rm.add_argument("gallery_dir")
    rm.add_argument("--issue", required=True, type=int)
    a = ap.parse_args(argv)

    if a.cmd == "check":
        try:
            print(summary(parse(decode(read(a.body)))))
            return 0
        except ThemeError as e:
            print("### 테마 확인 결과 ❌\n\n%s\n\n앱의 '테마 › 테마 사용자화'에서 테마를 길게 눌러 '코드 복사'를 누르고, "
                  "받은 글 전체를 이슈 본문의 '테마 코드' 칸에 붙여 넣어 주세요." % e)
            return 1

    path = os.path.join(a.gallery_dir, "themes.json")
    g = load_gallery(path)
    g["themes"] = [x for x in g["themes"] if str(x.get("id")) != str(a.issue)]
    if a.cmd == "publish":
        try:
            t = parse(decode(read(a.body)))
        except ThemeError as e:
            print(str(e), file=sys.stderr)
            return 1
        if not t["created"] and re.fullmatch(r"\d{4}-\d{2}-\d{2}", a.created[:10]):
            t["created"] = a.created[:10]
        g["themes"].append({
            "id": str(a.issue),
            "github": a.login[:40],
            "url": a.url if a.url.startswith("https://github.com/TechTree-Alt/NewSwipe/") else "",
            "name": t["name"],
            "code": encode(to_text(t)),
        })
    save_gallery(a.gallery_dir, g)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
