#!/usr/bin/env python3
"""프리셋·테마 갤러리 관리 (.github/workflows/presets.yml, themes.yml이 부른다).

프리셋은 GitHub 이슈의 '프리셋 올리기' 양식으로 받는다. 이슈 본문에 든 프리셋 코드(NewSwipe-Preset:...)를
앱(PresetCode.java)과 같은 방식으로 풀어 검사하고, 관리자가 이슈에 '프리셋(Presets)' 라벨을 달면 presets 브랜치의
gallery.json에 싣는다. 앱은 그 파일을 raw.githubusercontent.com에서 받아 갤러리로 보인다.

    python3 tools/presets.py check BODY_FILE
        이슈 본문을 검사해 이슈에 달 댓글(마크다운)을 표준 출력에 쓴다. 프리셋이 잘못됐으면 종료 코드 1.
    python3 tools/presets.py publish GALLERY_DIR BODY_FILE --issue N --login LOGIN --url URL --created YYYY-MM-DD
        gallery.json에 프리셋을 더하거나 (같은 이슈면) 바꾼다.
    python3 tools/presets.py remove GALLERY_DIR --issue N
        gallery.json에서 그 이슈의 프리셋을 뺀다.

    --kind theme을 붙이면 테마 갤러리(themes 브랜치의 themes.json, 앱의 '테마 › 테마 사용자화 › 테마 갤러리')로 다룬다:
    테마 부분만 담고 내 테마(theme_custom = true)를 켠 코드만 받는다 (앱의 테마 '코드 복사'·'갤러리에 올리기'가 만드는 코드).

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

PREFIX = "NewSwipe-Preset:"
MAX_JSON = 1 << 20
MAX_NAME, MAX_AUTHOR, MAX_DESCRIPTION = 60, 40, 2000
MAX_KEYS, MAX_STRING = 4000, 4000
PARTS = ("layout", "keys", "theme")
PART_NAMES = {"layout": "자판 배열·크기", "keys": "키 동작", "theme": "테마"}
TYPES = {"bool", "int", "long", "float", "string"}

THEME_README = """# NewSwipe 테마 갤러리

이 브랜치는 워크플로(.github/workflows/themes.yml)가 관리합니다. 직접 고치지 마세요.

- `themes.json`: 앱의 '테마 › 테마 사용자화 › 테마 갤러리'가 받는 목록
- 테마 올리기: https://github.com/TechTree-Alt/NewSwipe/issues/new?template=theme.yml
"""

README = """# NewSwipe 프리셋 갤러리

이 브랜치는 워크플로(.github/workflows/presets.yml)가 관리합니다. 직접 고치지 마세요.

- `gallery.json`: 앱의 '설정 › 프리셋 › 갤러리'가 받는 목록
- 프리셋 올리기: https://github.com/TechTree-Alt/NewSwipe/issues/new?template=preset.yml
"""


class PresetError(Exception):
    pass


def decode(text):
    """본문에서 프리셋 코드를 찾아 JSON 글로 되돌린다 (PresetCode.decode와 같은 규칙)."""
    at = text.find(PREFIX)
    if at < 0:
        raise PresetError("프리셋 코드(`NewSwipe-Preset:`로 시작하는 글)를 찾지 못했습니다.")
    pieces, piece = [], []
    for c in text[at + len(PREFIX):]:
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
            raw = d.decompress(packed, MAX_JSON + 1)
        except (ValueError, zlib.error):
            continue
        if len(raw) > MAX_JSON:
            raise PresetError("프리셋이 너무 큽니다.")
        if not d.eof:
            continue
        try:
            return raw.decode("utf-8")
        except UnicodeDecodeError:
            break
    raise PresetError("프리셋 코드가 손상되었거나 중간에 끊겼습니다. 앱에서 다시 복사해 처음부터 끝까지 붙여 넣어 주세요.")


def validate(text):
    """프리셋 JSON을 읽고 검사해 정리한 dict를 돌려준다."""
    try:
        p = json.loads(text)
    except ValueError:
        raise PresetError("프리셋 내용을 읽지 못했습니다.")
    if not isinstance(p, dict) or p.get("app") != "newswipe-preset" or not isinstance(p.get("version"), int) or p["version"] < 1:
        raise PresetError("NewSwipe 프리셋이 아닙니다.")
    parts = [x for x in PARTS if x in (p.get("parts") or [])]
    if not parts:
        raise PresetError("담은 부분(자판·키 동작·테마)이 없습니다.")
    settings = p.get("settings")
    if not isinstance(settings, dict) or len(settings) > MAX_KEYS:
        raise PresetError("설정 값을 읽지 못했습니다.")
    clean = {}
    for key, item in settings.items():
        if not isinstance(key, str) or not key or len(key) > 100 or not isinstance(item, dict):
            continue
        t, v = item.get("type"), item.get("value")
        if t not in TYPES or v is None:
            continue
        if t == "bool" and not isinstance(v, bool):
            continue
        if t in ("int", "long", "float") and (isinstance(v, bool) or not isinstance(v, (int, float))):
            continue
        if t == "string" and (not isinstance(v, str) or len(v) > MAX_STRING):
            continue
        clean[key] = {"type": t, "value": v}

    def text_field(name, limit):
        v = p.get(name, "")
        return v.strip()[:limit] if isinstance(v, str) else ""

    name = text_field("name", MAX_NAME)
    if not name:
        raise PresetError("프리셋 이름이 비어 있습니다. 앱에서 이름을 적고 다시 만들어 주세요.")
    created = p.get("created", "")
    if not (isinstance(created, str) and re.fullmatch(r"\d{4}-\d{2}-\d{2}", created)):
        created = ""
    return {
        "app": "newswipe-preset",
        "version": p["version"],
        "name": name,
        "author": text_field("author", MAX_AUTHOR),
        "description": text_field("description", MAX_DESCRIPTION),
        "created": created,
        "app_version": text_field("app_version", 30),
        "parts": parts,
        "settings": clean,
    }


def validate_theme(p):
    """테마 갤러리에 실을 수 있는 코드인지: 테마 부분만, 내 테마를 켠 값과 내 테마 값만 남긴다."""
    if p["parts"] != ["theme"]:
        raise PresetError("테마만 담은 코드가 아닙니다. 앱의 '테마 사용자화'에서 테마의 '코드 복사'나 '내 테마 갤러리에 올리기'로 받은 코드를 올려 주세요.")
    on = p["settings"].get("theme_custom")
    if not (on and on.get("type") == "bool" and on.get("value") is True):
        raise PresetError("내 테마가 담긴 코드가 아닙니다. 앱의 '테마 사용자화'에서 만든 테마의 코드를 올려 주세요.")
    p["settings"] = {k: v for k, v in p["settings"].items()
                     if k == "theme_custom" or (k.startswith("theme_c_") and v["type"] in ("int", "bool"))}
    return p


def theme_summary(p):
    lines = [
        "### 테마 확인 결과 ✅",
        "",
        "| 항목 | 내용 |",
        "| --- | --- |",
        "| 이름 | %s |" % md(p["name"]),
        "| 만든 사람 | %s |" % (md(p["author"]) or "(비어 있음: GitHub 아이디를 씁니다)"),
        "| 만든 날 | %s |" % (p["created"] or "(없음: 이슈를 연 날을 씁니다)"),
        "| 앱 버전 | %s |" % (md(p["app_version"]) or "-"),
        "",
        "**설명**",
        "",
        "> " + (md(p["description"]).replace("\n", "\n> ") or "(없음)"),
        "",
        "관리자가 확인한 뒤 `테마(Themes)` 라벨을 달면 앱의 테마 갤러리에 실립니다.",
        "테마를 고치려면 이 이슈의 코드를 새 코드로 바꿔 주세요 (실린 뒤에 고치면 관리자가 다시 승인해야 반영됩니다).",
    ]
    return "\n".join(lines)


def summary(p):
    lines = [
        "### 프리셋 확인 결과 ✅",
        "",
        "| 항목 | 내용 |",
        "| --- | --- |",
        "| 이름 | %s |" % md(p["name"]),
        "| 제작자 | %s |" % (md(p["author"]) or "(비어 있음: GitHub 아이디를 씁니다)"),
        "| 제작일 | %s |" % (p["created"] or "(없음: 이슈를 연 날을 씁니다)"),
        "| 앱 버전 | %s |" % (md(p["app_version"]) or "-"),
        "| 담은 부분 | %s |" % ", ".join(PART_NAMES[x] for x in p["parts"]),
        "| 설정 값 | %d개 |" % len(p["settings"]),
        "",
        "**설명**",
        "",
        "> " + (md(p["description"]).replace("\n", "\n> ") or "(없음)"),
        "",
        "관리자가 확인한 뒤 `프리셋(Presets)` 라벨을 달면 앱의 갤러리에 실립니다.",
        "프리셋을 고치려면 이 이슈의 코드를 새 코드로 바꿔 주세요 (실린 뒤에 고치면 관리자가 다시 승인해야 반영됩니다).",
    ]
    return "\n".join(lines)


def md(s):
    """표·인용 안에서 마크다운이 깨지거나 사람을 부르지 않게 한다."""
    return s.replace("|", "\\|").replace("@", "@​").replace("<", "&lt;")


def load_gallery(path):
    try:
        with open(path, encoding="utf-8") as f:
            g = json.load(f)
        if g.get("app") == "newswipe-gallery" and isinstance(g.get("presets"), list):
            return g
    except (OSError, ValueError):
        pass
    return {"app": "newswipe-gallery", "version": 1, "presets": []}


def save_gallery(gallery_dir, g, kind="preset"):
    g["updated"] = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    g["presets"].sort(key=lambda x: int(x.get("id", "0") or 0), reverse=True)   # 새 것부터
    with open(os.path.join(gallery_dir, gallery_file(kind)), "w", encoding="utf-8") as f:
        json.dump(g, f, ensure_ascii=False, indent=1)
        f.write("\n")
    readme = os.path.join(gallery_dir, "README.md")
    if not os.path.exists(readme):
        with open(readme, "w", encoding="utf-8") as f:
            f.write(THEME_README if kind == "theme" else README)


def gallery_file(kind):
    return "themes.json" if kind == "theme" else "gallery.json"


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
    for sp in (c, pb, rm):
        sp.add_argument("--kind", choices=("preset", "theme"), default="preset")
    a = ap.parse_args(argv)
    theme = a.kind == "theme"

    if a.cmd == "check":
        try:
            p = validate(decode(read(a.body)))
            print(theme_summary(validate_theme(p)) if theme else summary(p))
            return 0
        except PresetError as e:
            if theme:
                print("### 테마 확인 결과 ❌\n\n%s\n\n앱의 '테마 › 테마 사용자화'에서 테마를 길게 눌러 '코드 복사'를 누르고, "
                      "받은 글 전체를 이슈 본문의 '테마 코드' 칸에 붙여 넣어 주세요." % e)
                return 1
            print("### 프리셋 확인 결과 ❌\n\n%s\n\n앱의 '설정 › 프리셋 › 내 설정으로 프리셋 내보내기'에서 "
                  "'코드 복사'를 눌러 받은 글 전체를 이슈 본문의 '프리셋 코드' 칸에 붙여 넣어 주세요." % e)
            return 1

    path = os.path.join(a.gallery_dir, gallery_file(a.kind))
    g = load_gallery(path)
    g["presets"] = [x for x in g["presets"] if str(x.get("id")) != str(a.issue)]
    if a.cmd == "publish":
        try:
            p = validate(decode(read(a.body)))
            if theme:
                p = validate_theme(p)
        except PresetError as e:
            print(str(e), file=sys.stderr)
            return 1
        if not p["created"] and re.fullmatch(r"\d{4}-\d{2}-\d{2}", a.created[:10]):
            p["created"] = a.created[:10]
        p["id"] = str(a.issue)
        p["github"] = a.login[:40]
        p["url"] = a.url if a.url.startswith("https://github.com/TechTree-Alt/NewSwipe/") else ""
        g["presets"].append(p)
    save_gallery(a.gallery_dir, g, a.kind)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
