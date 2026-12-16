#!/bin/bash
# 밀어 쓰기 인식 평가 (dict/eval/GlideEval.java). Android SDK 없이 JDK만으로 앱의 인식 코드를 컴파일해 돌린다.
#   dict/eval/run_glide_eval.sh DICT_DIR TEST_FILE [GlideEval 옵션...]
# 예: dict/eval/run_glide_eval.sh app/src/main/assets dict/eval/en_chat_test.txt
#     dict/eval/run_glide_eval.sh app/src/main/assets dict/eval/ko_chat_test.txt --layout ns7 --show 20
#     dict/eval/run_glide_eval.sh app/src/main/assets dict/eval/data/chat_q_dev.txt --user normal --set pathWeight=4
set -e
ROOT=$(cd "$(dirname "$0")/../.." && pwd)
OUT=${EVAL_OUT:-$(mktemp -d)}
# 인식기가 쓰는 클래스만 컴파일한다 (-sourcepath로 필요한 것만 따라간다, Android 클래스는 쓰지 않는다).
javac -nowarn -encoding UTF-8 -d "$OUT/classes" -sourcepath "$ROOT/app/src/main/java" "$ROOT/dict/eval/GlideEval.java" 2>&1 \
    | grep -v '^Note:\|JAVA_TOOL_OPTIONS' || true
java -Xmx2g -Dstdout.encoding=UTF-8 -Dfile.encoding=UTF-8 -cp "$OUT/classes" com.alternative_studios.newswipe.suggest.GlideEval "$@" 2>&1 | grep -v JAVA_TOOL_OPTIONS
