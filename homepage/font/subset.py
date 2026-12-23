# /// script
# dependencies = ["fonttools", "brotli"]
# ///
"""홈페이지 글꼴을 만든다. index.html의 문구를 바꾼 뒤에 저장소 맨 위에서 한 번 돌린다.

  uv run homepage/font/subset.py

uv가 없으면:

  pip install fonttools brotli && python3 homepage/font/subset.py

빠진 글자가 있는지만 볼 때는 뒤에 --check를 붙인다. 받아 둔 원본이 있으면 그 파일의 자리를 뒤에 적는다.

만드는 파일
- font.css: index.html에 나오는 글자, 한글 낱자(ㄱ~ㅣ), 아래 COMMON. 글꼴을 CSS 안에 넣어(data:) 요청 한 번으로 끝낸다.
- extra.woff2: 나머지 KS X 1001 한글. font.css에 없는 글자가 페이지에 있을 때만 브라우저가 받는다. 문구를 바꾸고
  이 스크립트를 돌리지 않았을 때의 대비다.

원본: Pretendard 1.3.9 가변 글꼴 (SIL OFL 1.1, OFL.txt). SRC에서 자동으로 받는다.
고친 글꼴에는 원래 이름을 쓸 수 없어 NewSwipe Web으로 이름을 바꾼다.
"""
import base64
import io
import pathlib
import re
import sys
import urllib.request

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

HERE = pathlib.Path(__file__).resolve().parent
CSS = HERE / "font.css"
EXTRA = HERE / "extra.woff2"
SRC = "https://cdn.jsdelivr.net/npm/pretendard@1.3.9/dist/web/variable/woff2/PretendardVariable.woff2"

# 문구를 조금 고쳐도 빠지지 않게 더 담는 글자: 앱 화면·README·안내 글에 자주 나오는 600자
COMMON = (
    "가각간갈감갑값갔강같개갤거건걸검것게겠겨격결겹겼경계고곡곧골곱곳공과곽관교구국굵권규균그근글금급긋기긴길김깁깃까깐깔깜깥"
    "깨꺼꺾껐께꼭꼴꽉꾸꾼꿀꿈꿔꿨뀌뀐뀔끄끈끊끌끔끝끼나난날남났낮낱내낸낼냥너넉널넓넘넣네넷노높놓누눈눌눠뉜뉴느는늘능늦니닌닐"
    "다단닫달담당닿대더던덜덮데도돈돌동돼됐되된될됨됩두둔둘둡둥뒤뒷드든들듯등디딩따때떠떨떼뗀뗄또똑뛴뜨뜬띄띠라락란람랐랑래랙"
    "량러런럴럼럽렀레려력렬렷렸례로록롤롭료루류률르른를름릅리릭린릴림립릿링마막만많말맞맡매맥맨맵머먹먼멈멍메며면명몇모목못무"
    "묶문묻물뭉므미민믿밀및밑바밖반받발밝방배백버번벌범법벗벨변별병보복본볼봐부분불붙뷰브블비빈빌빛빠빡빨빼뺀뿐사삭산살삼상새"
    "색생서섞선설성세섹센셀셋션소속손솟쇠수순술숨숫쉼스슬습슷시식신실심십싸싼쌍쌓써썼쓰쓴쓸씁씩아안앉않알암압았앞애앤앱야약양"
    "어억언얹얼업없엇었에엔여역연열였영옅옆예옛오온올옮와완왔외왼요용우운울움웃워원웠웹위윗유윤율으은을음응의이인일읽임입잇있"
    "잊자작잘잠잡장재잰저적전절점접정제져졌조족존좁종좋좌주준줄중줘즐지직진질짐집짓짙짜짝짧째쪽쯤차찬찮참창찾채처천첫청체쳐쳤"
    "초촉최추축춘출춤춰취측층치칙친칠침칩카칸캐캡커컨켜켠켤켬켰코콘쿼크큰클큼키타탐탕태택탭터턴털테텍템토통투튀트특튼틀틈티틱"
    "틸파판패팩퍼페편펼평포폭폰폴표푼풀풍프플피픽핀필하학한할함합항해했행향허험헤혀현형호혼홈화확환활회횟효후훑휴흐흔흰히힌힘"
)
KS = "".join(bytes([a, b]).decode("euc-kr") for a in range(0xB0, 0xC9) for b in range(0xA1, 0xFF))

page = {ord(c) for c in (HERE.parent / "index.html").read_text("utf8") if ord(c) >= 32}


def make(chars, name, source):
    """source에서 chars만 담고 굵기를 400~700으로 줄인 woff2."""
    font = instancer.instantiateVariableFont(TTFont(io.BytesIO(source)), {"wght": (400, 700)})
    for rec in font["name"].names:
        if rec.nameID in (1, 3, 4, 6, 16, 25):
            rec.string = name.replace(" ", "") if rec.nameID in (3, 6, 25) else name
    options = subset.Options()
    options.flavor = "woff2"
    options.layout_features = ["kern", "liga", "calt", "ccmp", "locl", "mark", "mkmk"]
    tool = subset.Subsetter(options)
    tool.populate(unicodes=chars)
    tool.subset(font)
    out = io.BytesIO()
    subset.save_font(font, out, options)
    return out.getvalue()


def check():
    data = re.search(r"base64,([^)]+)\)", CSS.read_text("utf8")).group(1)
    missing = page - set(TTFont(io.BytesIO(base64.b64decode(data))).getBestCmap())
    print("빠진 글자: " + "".join(map(chr, sorted(missing))) if missing else "빠진 글자 없음")
    return bool(missing)


if "--check" not in sys.argv:
    given = [a for a in sys.argv[1:] if not a.startswith("-")]
    source = pathlib.Path(given[0]).read_bytes() if given else urllib.request.urlopen(SRC, timeout=60).read()
    main = page | set(range(32, 127)) | set(range(0x3131, 0x3164)) | set(map(ord, COMMON))
    font = make(main, "NewSwipe Web", source)
    EXTRA.write_bytes(make(set(map(ord, KS)) - main, "NewSwipe Web Extra", source))
    face = "@font-face{font-family:\"%s\";font-weight:400 700;font-display:swap;src:url(%s) format(\"woff2\")}\n"
    CSS.write_text(
        "/* subset.py가 만든 파일. Pretendard(SIL OFL 1.1, OFL.txt)에서 필요한 글자만 담았다 */\n"
        + face % ("NewSwipe Web Extra", "extra.woff2")
        + face % ("NewSwipe Web", "data:font/woff2;base64," + base64.b64encode(font).decode()), "utf8")
    print(f"font.css {len(main)}자 {CSS.stat().st_size // 1024}KB, extra.woff2 {EXTRA.stat().st_size // 1024}KB")
sys.exit(check())
