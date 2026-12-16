package com.alternative_studios.newswipe.suggest;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * 밀어 쓰기 인식의 정확도를 잰다 (dict/eval/run_glide_eval.sh로 돌린다). 앱의 인식 코드({@link GlideDecoder})를 그대로 쓴다.
 *
 * <p>평가 문장의 단어마다 사람이 그은 것 같은 자취를 만들어 인식시키고, 사용자가 느끼는 결과로 센다.
 * <ul>
 *   <li>바로 맞음: 첫 후보가 그 단어다 (손댈 것 없이 들어간다).</li>
 *   <li>한 번 눌러 고침: 2·3번째 후보에 있다 (추천란에서 한 번 누른다).</li>
 *   <li>다시 써야 함: 세 후보에 없다 (지우고 다시 긋거나 쳐야 한다).</li>
 *   <li>체감 수정 시간: 단어마다 한 번 눌러 고치면 {@link #TAP_FIX_S}초, 다시 써야 하면 {@link #REDO_S}초가 든다고 보고 더한 평균.
 *       바로 맞은 비율만 보면 '거의 맞는' 경우와 '엉뚱한' 경우가 같아 보이므로 이것을 함께 본다.</li>
 *   <li>밀어 쓸 수 없는 말: 사전에 없어 처음부터 인식할 수 없는 말 (한 글자 영어 단어처럼 키를 하나만 지나는 말은 따로 센다).
 *       맞음 비율은 사전에 있는 말만으로 잰다.</li>
 * </ul>
 *
 * <p>자취 흉내 (키 크기는 실제 휴대폰처럼 mm로 잰다: 자판 폭 {@link #BOARD_MM}mm를 열 수로 나눈 폭, 줄 높이 {@link #ROW_MM}mm.
 * 열이 적은 자판은 키가 커서 손 떨림이 상대적으로 작다):
 * <ol>
 *   <li>글자 키마다 가운데에서 손 떨림만큼 벗어난 곳을 겨눈다 (사용자마다 σ가 다르다). 자취 전체가 한쪽으로 치우치기도 한다.</li>
 *   <li>겨눈 곳을 Catmull-Rom 곡선으로 잇는다. 구간마다 걸리는 시간은 거리의 제곱근에 비례한다 (짧은 구간은 느리게).</li>
 *   <li>120Hz로 찍고 이동 평균으로 다듬는다: 빨리 그을수록 모서리를 깎는다. 손끝 떨림을 조금 더한다.</li>
 * </ol>
 * 사용자: careful(또박또박), normal(보통), sloppy(빠르고 대충). 기본은 셋 다 잰다.
 *
 * <p>사용법: java ... GlideEval DICT_DIR TEST_FILE [옵션]
 *   --lang ko|en           언어 (기본: 파일에 한글이 있으면 ko)
 *   --layout NAME          자판: qwerty(영어), dan8(8열 단모음, 기본), ns7(NewSwipe 단모음), dubeolsik(두벌식), balanced(균형 배열),
 *                          sebeol(세벌 그어 쓰기: 초성·모음·받침 줄, 기본 키 차례 '자판 자리'),
 *                          sebeol-keyboard / sebeol-shortest / sebeol-alphabet (키 차례를 골라),
 *                          sebeol-merged(두 묶음 배열: 자음 3×3 + 단모음 모음, 6열), sebeol-merged-차례,
 *                          sebeol-blocks(세 묶음 배열: 왼쪽 초성·가운데 모음·오른쪽 받침, 8열), sebeol-blocks-차례,
 *                          또는 직접 적은 줄 (아래)
 *                          m6:자음9/모음8  두 묶음 배열 (자음 3×3, 모음 3줄×3칸 줄 차례로: 초성·받침 같은 키)
 *                          r8:초성9/모음6/받침9  세 묶음 배열 (묶음마다 줄 차례로 적는다: 초성 3×3, 모음 3×2, 받침 3×3)
 *                          s3:초성줄/모음줄/받침줄  초성·모음·받침 세 줄 (받침 줄 키는 받침만 받는다). '.'은 빈 칸
 *                          c2:자음줄/모음줄        자음 한 줄(초성·받침 함께)과 모음 한 줄
 *                          줄마다 묶음 자모(ㅂ=ㅃㅍ, ㅈ=ㅉㅊ, ㄷ=ㄸㅌ, ㄱ=ㄲㅋ, ㅅ=ㅆ, ㅇ=ㅎ, ㅏ=ㅑ ...)를 같은 키로 본다
 *   --user NAME            careful | normal | sloppy | all (기본 all)
 *   --max N                단어 수 (기본 3000, 문장에서 앞에서부터 고르게)
 *   --split dev|test|all   문장을 번갈아 dev(홀수 줄)·test(짝수 줄)로 나눠 쓴다 (기본 all). 계수는 dev로만 맞춘다
 *   --seed N               난수 씨앗 (기본 11)
 *   --set NAME=VAL         인식기 계수를 바꿔 본다 (GlideDecoder의 필드: vertexWeight, pathWeight, priorWeight ...).
 *                          기본은 앱과 같은 계수 (GlideDecoder.configure)
 *   --show N               틀린 예를 N개 찍는다
 *   --show-ties            키 차례가 같은 말(거·꺼처럼 접은 글자만 다른 말)에 1위를 내준 단어를 모두 찍는다
 *   --no-context           앞 단어(다음 단어 사전)를 쓰지 않는다
 *   --learn                앞 문장을 사용자가 쓴 글로 보고 배운다 (쓴 단어 횟수, 두 번 쓴 사전 밖 단어를 그어 쓰기 후보로).
 *                          사전 밖이어도 배운 말은 맞음 비율에 넣는다
 *   --sim curve|line       자취 흉내 방식 (기본 curve). line은 맞추기에 쓰지 않은 다른 손 모형으로, 계수가 흉내 방식에 지나치게
 *                          맞춰지지 않았는지 본다: 글자 사이를 곧게 긋되 모서리에서 잠깐 머뭇거리고(min-jerk), 세로로 더 흔들리고,
 *                          손을 떼기 전에 그은 쪽으로 조금 지나친다
 *   --tune A,B,...         계수 A, B ...를 하나씩 1.4배·1/1.4배로 바꿔 보며, 두 손 모형 × 세 사용자의 체감 수정 시간 평균이 가장 작은 값을 찾는다
 *                          (자취는 한 번 만들어 같은 것으로 견준다). 찾은 값을 --set 꼴로 찍는다. dev로만 맞춘다
 */
public final class GlideEval {
    static final float BOARD_MM = 68f, ROW_MM = 9.5f;
    static final float TAP_FIX_S = 0.9f, REDO_S = 3.5f;
    /** 자취 흉내 방식 (--sim line이면 false). */
    static boolean curveSim = true;

    /** 사용자 흉내: 겨눈 곳의 흩어짐(mm), 자취 전체의 치우침(mm), 빠르기(1 = 보통), 다듬는 창(점 수). */
    static final class User {
        final String name;
        final float sigma, bias, speed;
        final int smooth;

        User(String name, float sigma, float bias, float speed, int smooth) {
            this.name = name;
            this.sigma = sigma;
            this.bias = bias;
            this.speed = speed;
            this.smooth = smooth;
        }
    }

    static final User[] USERS = {
            new User("careful", 1.3f, 0.5f, 0.8f, 3),
            new User("normal", 2.0f, 0.8f, 1.0f, 5),
            new User("sloppy", 2.8f, 1.2f, 1.35f, 8),
    };

    static final String[][] QWERTY = {
            {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
            {"z", "x", "c", "v", "b", "n", "m"},
    };
    static final float[] QWERTY_OFFSETS = {0f, 0.5f, 1.5f};
    static final String[][] DAN8 = {
            {"ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅅ", "ㅗ", "ㅐ", "ㅔ"},
            {"ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅎ", "ㅓ", "ㅏ", "ㅣ"},
            {"", "ㅋ", "ㅌ", "ㅊ", "ㅍ", "ㅜ", "ㅡ"},
    };
    static final String[][] NS7 = {
            {"ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅗ", "ㅐ", "ㅔ"},
            {"ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅓ", "ㅏ", "ㅣ"},
            {"ㅍ", "ㅋ", "ㅎ", "ㅅ", "ㅜ", "ㅡ"},
    };
    static final String[][] DUBEOLSIK = com.alternative_studios.newswipe.hangul.Dubeolsik.rows();
    /** 자·모음 균형 배열 (8열 단모음, 10칸 폭): 자음 5열은 왼쪽 끝부터, 모음 3열은 오른쪽 절반의 가운데. */
    static final String[][] BALANCED = {
            {"ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅅ", "", "ㅗ", "ㅐ", "ㅔ"},
            {"ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅎ", "", "ㅓ", "ㅏ", "ㅣ"},
            {"", "ㅋ", "ㅌ", "ㅊ", "ㅍ", "", "ㅜ", "ㅡ"},
    };

    /** 세벌 그어 쓰기 자판에서 키 하나가 함께 맡는 자모 (밀기로 넣는 글자, {@link com.alternative_studios.newswipe.hangul.Sebeol#variants}). */
    static String[] folded(char c) {
        return com.alternative_studios.newswipe.hangul.Sebeol.row(com.alternative_studios.newswipe.hangul.Sebeol.variants(c));
    }

    /** 줄 글자열들로 자판을 만든다. finalRow번째 줄의 키는 받침 키 (-1이면 없음). 키 자리는 (칸 + 0.5 + 줄 들여쓰기, 줄 + 0.5). */
    static GlideKeys rowsLayout(String[] rows, int finalRow, float[] offsets) {
        GlideKeys.Builder b = new GlideKeys.Builder();
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                char ch = rows[r].charAt(c);
                if (ch == '.') continue;
                float off = offsets == null ? 0 : offsets[r];
                b.addKey(off + c + 0.5f, r + 0.5f, new String[]{String.valueOf(ch)}, folded(ch), r == finalRow);
            }
        }
        return b.build();
    }

    /** 세벌 그어 쓰기 자판 (앱의 KeyboardLayout과 같은 배치): "sebeol"은 기본 키 차례, "sebeol-차례"는 그 차례. 아니면 name 그대로. */
    static String sebeol(String name) {
        if (name.equals("sebeol-merged")) name = "sebeol-merged-" + com.alternative_studios.newswipe.hangul.Sebeol.ORDERS[0];
        if (name.startsWith("sebeol-merged-")) {
            String order = name.substring("sebeol-merged-".length());
            if (!java.util.Arrays.asList(com.alternative_studios.newswipe.hangul.Sebeol.ORDERS).contains(order)) {
                throw new IllegalArgumentException("layout " + name);
            }
            return "m6:" + com.alternative_studios.newswipe.hangul.Sebeol.blockInitials(order) + "/"
                    + String.join("", com.alternative_studios.newswipe.hangul.Sebeol.MERGED_VOWELS);
        }
        if (name.equals("sebeol-blocks")) name = "sebeol-blocks-" + com.alternative_studios.newswipe.hangul.Sebeol.ORDERS[0];
        if (name.startsWith("sebeol-blocks-")) {
            String order = name.substring("sebeol-blocks-".length());
            if (!java.util.Arrays.asList(com.alternative_studios.newswipe.hangul.Sebeol.ORDERS).contains(order)) {
                throw new IllegalArgumentException("layout " + name);
            }
            String c = com.alternative_studios.newswipe.hangul.Sebeol.blockInitials(order);
            return "r8:" + c + "/" + com.alternative_studios.newswipe.hangul.Sebeol.blockVowels(order) + "/" + c;
        }
        if (name.equals("sebeol")) name = "sebeol-" + com.alternative_studios.newswipe.hangul.Sebeol.ORDERS[0];
        if (!name.startsWith("sebeol-")) return name;
        String order = name.substring("sebeol-".length());
        if (!java.util.Arrays.asList(com.alternative_studios.newswipe.hangul.Sebeol.ORDERS).contains(order)) {
            throw new IllegalArgumentException("layout " + name);
        }
        return "s3:" + String.join("/", com.alternative_studios.newswipe.hangul.Sebeol.rows(order));
    }

    static GlideKeys layout(String name) {
        name = sebeol(name);
        if (name.startsWith("m6:")) {
            // 두 묶음 배열: 자음 3×3(0~2열, 초성·받침 같은 키), 모음 3줄×3칸(3~5열). 묶음 글자열은 줄 차례로 적는다
            String[] b = name.substring(3).split("/");
            GlideKeys.Builder kb = new GlideKeys.Builder();
            for (int blk = 0; blk < 2; blk++) {
                for (int i = 0; i < b[blk].length(); i++) {
                    char ch = b[blk].charAt(i);
                    if (ch == '.') continue;
                    kb.addKey(blk * 3 + i % 3 + 0.5f, i / 3 + 0.5f, new String[]{String.valueOf(ch)}, folded(ch));
                }
            }
            return kb.build();
        }
        if (name.startsWith("r8:")) {
            // 세 묶음 배열: 초성 3×3(0~2열), 모음 3줄×2열(3~4열), 받침 3×3(5~7열). 묶음 글자열은 줄 차례로 적는다
            String[] b = name.substring(3).split("/");
            GlideKeys.Builder kb = new GlideKeys.Builder();
            for (int blk = 0; blk < 3; blk++) {
                int col0 = com.alternative_studios.newswipe.hangul.Sebeol.BLOCK_START[blk];
                int w = com.alternative_studios.newswipe.hangul.Sebeol.BLOCK_WIDTH[blk];
                for (int i = 0; i < b[blk].length(); i++) {
                    char ch = b[blk].charAt(i);
                    kb.addKey(col0 + i % w + 0.5f, i / w + 0.5f, new String[]{String.valueOf(ch)}, folded(ch), blk == 2);
                }
            }
            return kb.build();
        }
        if (name.startsWith("s3:") || name.startsWith("c2:")) {
            String[] rows = name.substring(3).split("/");
            int cols = 0;
            for (String r : rows) cols = Math.max(cols, r.length());
            float[] off = new float[rows.length];
            for (int r = 0; r < rows.length; r++) off[r] = (cols - rows[r].length()) / 2f;   // 짧은 줄은 가운데에
            return rowsLayout(rows, name.startsWith("s3:") ? 2 : -1, off);
        }
        switch (name) {
            case "qwerty": return GlideKeys.grid(QWERTY, QWERTY_OFFSETS);
            case "dan8": return GlideKeys.grid(DAN8, null);
            case "ns7": return GlideKeys.grid(NS7, null);
            case "dubeolsik": return GlideKeys.grid(DUBEOLSIK, QWERTY_OFFSETS);
            case "balanced": return GlideKeys.grid(BALANCED, new float[]{0f, 0f, 0f});
            default: throw new IllegalArgumentException("layout " + name);
        }
    }

    static int columns(String name) {
        name = sebeol(name);
        if (name.startsWith("r8:")) return com.alternative_studios.newswipe.hangul.Sebeol.BLOCK_COLUMNS;
        if (name.startsWith("m6:")) return 6;
        if (name.startsWith("s3:") || name.startsWith("c2:")) {
            int cols = 0;
            for (String r : name.substring(3).split("/")) cols = Math.max(cols, r.length());
            return Math.max(cols, name.startsWith("s3:") ? 9 : 0);
        }
        switch (name) {
            case "dan8": return 8;
            case "ns7": return 7;
            default: return 10;
        }
    }

    public static void main(String[] args) throws Exception {
        String dictDir = args[0], testFile = args[1];
        String lang = null, layoutName = null, userName = "all", split = "all";
        int max = 3000, seed = 11, show = 0;
        boolean context = true;
        String[] tune = null;
        List<String[]> sets = new ArrayList<>();
        for (int i = 2; i < args.length; i++) {
            switch (args[i]) {
                case "--lang": lang = args[++i]; break;
                case "--layout": layoutName = args[++i]; break;
                case "--user": userName = args[++i]; break;
                case "--max": max = Integer.parseInt(args[++i]); break;
                case "--split": split = args[++i]; break;
                case "--seed": seed = Integer.parseInt(args[++i]); break;
                case "--show": show = Integer.parseInt(args[++i]); break;
                case "--no-context": context = false; break;
                case "--learn": learn = true; break;
                case "--show-ties": showTies = true; break;
                case "--set": sets.add(args[++i].split("=", 2)); break;
                case "--tune": tune = args[++i].split(","); break;
                case "--sim": curveSim = !args[++i].equals("line"); break;
                default: throw new IllegalArgumentException(args[i]);
            }
        }
        List<String> lines = Files.readAllLines(new File(testFile).toPath(), StandardCharsets.UTF_8);
        lines.removeIf(l -> l.isEmpty() || l.startsWith("#"));
        if (lang == null) {
            lang = "en";
            for (String l : lines) if (l.chars().anyMatch(c -> c >= 0xAC00 && c <= 0xD7A3)) { lang = "ko"; break; }
        }
        boolean korean = lang.equals("ko");
        if (layoutName == null) layoutName = korean ? "dan8" : "qwerty";
        List<String> picked = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            if (split.equals("dev") && i % 2 != 0) continue;
            if (split.equals("test") && i % 2 != 1) continue;
            picked.add(lines.get(i));
        }
        // 단어 (앞 단어와 함께)
        List<String[]> words = new ArrayList<>();
        for (String line : picked) {
            String prev = null;
            for (String raw : line.split("\\s+")) {
                String w = clean(raw, korean);
                if (w == null) {
                    prev = null;
                    continue;
                }
                words.add(new String[]{w, prev});
                prev = w;
            }
        }
        if (words.size() > max) {
            double step = words.size() / (double) max;
            if (learn) {
                // 모든 단어를 차례로 배우되, 고르게 고른 max개만 그어 본다 (세 번째 칸이 "1"이면 그을 단어)
                for (int i = 0; i < max; i++) {
                    String[] wp = words.get((int) (i * step));
                    words.set((int) (i * step), new String[]{wp[0], wp[1], "1"});
                }
            } else {
                List<String[]> even = new ArrayList<>();
                for (int i = 0; i < max; i++) even.add(words.get((int) (i * step)));
                words = even;
            }
        }
        WordDictionary dict;
        try (InputStream in = new FileInputStream(new File(dictDir, korean ? "dict_ko.bin" : "dict_en.bin"))) {
            dict = WordDictionary.load(in);
        }
        NextWords next = null;
        File nf = new File(dictDir, "dict_ko_next.bin");
        if (korean && context && nf.exists()) {
            try (InputStream in = new FileInputStream(nf)) {
                next = NextWords.load(in, dict.size());
            }
        }
        GlideKeys keys = layout(layoutName);
        GlideDecoder dec = new GlideDecoder();
        dec.configure(keys, korean);   // 앱과 같은 계수(자판에 맞춘 값)에서 시작하고, --set으로 바꾼다
        for (String[] s : sets) {
            java.lang.reflect.Field f = GlideDecoder.class.getDeclaredField(s[0]);
            f.setAccessible(true);
            if (f.getType() == int.class) f.setInt(dec, Integer.parseInt(s[1]));
            else f.setFloat(dec, Float.parseFloat(s[1]));
        }
        dec.setNextWords(next);
        System.out.printf(Locale.ROOT, "자판 %s, 단어 %d개 (%s, 문장 %d개)%n", layoutName, words.size(), testFile, picked.size());
        float keyW = BOARD_MM / columns(layoutName), keyH = ROW_MM;
        if (tune != null && learn) throw new IllegalArgumentException("--tune과 --learn은 함께 쓰지 않는다 (--set으로 견준다)");
        if (tune != null) {
            tune(dec, keys, dict, words, keyW, keyH, seed, tune);
            return;
        }
        for (User u : USERS) {
            if (!userName.equals("all") && !userName.equals(u.name)) continue;
            run(dec, keys, dict, words, u, keyW, keyH, new Random(seed), show, korean);
        }
    }

    /** --show-ties: 키 차례가 같은 말에 1위를 내준 단어를 모두 찍는다 (탭으로 나눈 줄: 단어, 1위, 앞 단어, 후보). */
    static boolean showTies;

    /** --learn: 앞 문장들을 사용자가 쓴 것으로 보고 배운다. */
    static boolean learn;

    /**
     * 앱의 학습을 흉내 낸다: 쓴 단어의 횟수 (UsageHistory, 최대 {@link UsageHistory#MAX_WORDS}개)와, 두 번 넘게 쓴 사전 밖 단어
     * (UserDictionary의 아는 단어, 그어 쓰기 후보). 평가 문장은 여러 사람의 글이라 한 사람의 말버릇보다 넓다는 점에 주의한다.
     */
    static final class Learner {
        final WordDictionary dict;
        final Map<String, long[]> counts = new java.util.HashMap<>();   // 단어 → {횟수, 마지막으로 쓴 차례}
        final List<String> extra = new ArrayList<>();
        long total, clock;
        int[] ids = new int[0], cs = new int[0];
        boolean dirty = true;

        Learner(WordDictionary dict) {
            this.dict = dict;
        }

        void record(String w) {
            long[] c = counts.computeIfAbsent(w, k -> new long[2]);
            c[0]++;
            c[1] = ++clock;
            total++;
            if (c[0] == UserDictionary.KNOWN_COUNT && !dict.contains(w)) extra.add(w);
            if (counts.size() > UsageHistory.MAX_WORDS) {
                // 한 번만 쓰고 오래된 것부터 10%를 덜어 낸다
                List<Map.Entry<String, long[]>> all = new ArrayList<>(counts.entrySet());
                all.sort((a, b) -> a.getValue()[0] != b.getValue()[0] ? Long.compare(a.getValue()[0], b.getValue()[0])
                        : Long.compare(a.getValue()[1], b.getValue()[1]));
                for (int i = 0; i < UsageHistory.MAX_WORDS / 10; i++) counts.remove(all.get(i).getKey());
            }
            dirty = true;
        }

        void apply(GlideDecoder dec) {
            if (dirty) {
                List<long[]> l = new ArrayList<>();
                for (Map.Entry<String, long[]> e : counts.entrySet()) {
                    int id = dict.indexOf(e.getKey());
                    if (id >= 0) l.add(new long[]{id, e.getValue()[0]});
                }
                l.sort((a, b) -> Long.compare(a[0], b[0]));
                ids = new int[l.size()];
                cs = new int[l.size()];
                for (int i = 0; i < ids.length; i++) {
                    ids[i] = (int) l.get(i)[0];
                    cs[i] = (int) l.get(i)[1];
                }
                dirty = false;
            }
            dec.setMine(ids, cs, ids.length, total);
        }
    }

    /** 미리 만든 자취 하나: 단어, 앞 단어, 자취. */
    static final class Trial {
        final String word, prev;
        final float[][] g;

        Trial(String word, String prev, float[][] g) {
            this.word = word;
            this.prev = prev;
            this.g = g;
        }
    }

    static void tune(GlideDecoder dec, GlideKeys keys, WordDictionary dict, List<String[]> words, float keyW, float keyH, int seed,
                     String[] names) throws Exception {
        List<List<Trial>> sets = new ArrayList<>();
        int[] seq = new int[64];
        // 두 손 모형(curve·line) × 세 사용자로 만든 자취의 평균을 줄인다 (한 흉내 방식에만 맞춰지지 않게)
        boolean was = curveSim;
        for (boolean curve : new boolean[]{true, false}) {
            curveSim = curve;
            for (User u : USERS) {
                Random rnd = new Random(seed);
                List<Trial> t = new ArrayList<>();
                for (String[] wp : words) {
                    int kn = keys.keys(wp[0], seq);
                    if (kn < 2 || !dict.contains(wp[0])) continue;
                    t.add(new Trial(wp[0], wp[1], gesture(keys, seq, kn, u, keyW, keyH, rnd)));
                }
                sets.add(t);
            }
        }
        curveSim = was;
        java.lang.reflect.Field[] fields = new java.lang.reflect.Field[names.length];
        for (int i = 0; i < names.length; i++) {
            fields[i] = GlideDecoder.class.getDeclaredField(names[i]);
            fields[i].setAccessible(true);
        }
        double best = objective(dec, keys, dict, sets);
        System.out.printf(Locale.ROOT, "시작: %.4f%n", best);
        for (int round = 0; round < 6; round++) {
            boolean improved = false;
            for (java.lang.reflect.Field f : fields) {
                float base = f.getFloat(dec);
                for (float mul : new float[]{1.4f, 1 / 1.4f}) {
                    float v = base == 0 ? (mul > 1 ? 0.1f : 0f) : base * mul;
                    while (true) {
                        f.setFloat(dec, v);
                        double o = objective(dec, keys, dict, sets);
                        if (o < best - 1e-4) {
                            best = o;
                            base = v;
                            improved = true;
                            System.out.printf(Locale.ROOT, "  %s=%.4f → %.4f%n", f.getName(), v, o);
                            v = v * mul;
                        } else {
                            break;
                        }
                    }
                    f.setFloat(dec, base);
                }
            }
            if (!improved) break;
        }
        StringBuilder sb = new StringBuilder("찾은 값:");
        for (java.lang.reflect.Field f : fields) sb.append(String.format(Locale.ROOT, " --set %s=%.4f", f.getName(), f.getFloat(dec)));
        System.out.println(sb + String.format(Locale.ROOT, "  (%.4f)", best));
    }

    /** 손 모형·사용자마다 체감 수정 시간의 평균. */
    static double objective(GlideDecoder dec, GlideKeys keys, WordDictionary dict, List<List<Trial>> sets) {
        double sum = 0;
        for (List<Trial> set : sets) {
            double cost = 0;
            for (Trial t : set) {
                List<GlideDecoder.Candidate> r = dec.decode(t.g[0], t.g[1], t.g[0].length, keys, dict, null, t.prev, 3);
                int rank = -1;
                for (int i = 0; i < r.size(); i++) if (r.get(i).word.equals(t.word)) rank = i;
                cost += rank == 0 ? 0 : rank > 0 ? TAP_FIX_S : REDO_S;
            }
            sum += cost / Math.max(1, set.size());
        }
        return sum / sets.size();
    }

    /** 평가할 단어로 다듬는다 (앞뒤 문장 부호를 떼고, 영어는 소문자로). 평가하지 않을 말이면 null. */
    static String clean(String raw, boolean korean) {
        int s = 0, e = raw.length();
        while (s < e && !Character.isLetter(raw.charAt(s))) s++;
        while (e > s && !Character.isLetter(raw.charAt(e - 1))) e--;
        if (s >= e) return null;
        String w = raw.substring(s, e);
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (korean ? !(c >= 0xAC00 && c <= 0xD7A3) : !(Character.isLetter(c) && c < 128 || c == '\'')) return null;
        }
        return korean ? w : w.toLowerCase(Locale.ROOT);
    }

    static void run(GlideDecoder dec, GlideKeys keys, WordDictionary dict, List<String[]> words, User u, float keyW, float keyH,
                    Random rnd, int show, boolean korean) {
        int total = 0, oov = 0, single = 0, top1 = 0, top3 = 0;
        double fixCost = 0, pathMm = 0, strokeMs = 0;
        int syllables = 0, tied = 0;
        int[] seq2 = new int[64];
        long[] times = new long[words.size()];
        int nt = 0;
        long scored = 0;
        int[] seq = new int[64];
        Map<Integer, int[]> byLen = new LinkedHashMap<>();   // 키 수 → {단어 수, 바로 맞음}
        List<String> fails = new ArrayList<>();
        Learner learner = learn ? new Learner(dict) : null;
        boolean sampledOnly = false;
        for (String[] wp : words) if (wp.length > 2) sampledOnly = true;
        for (String[] wp : words) {
            String w = wp[0];
            if (learner != null && sampledOnly && wp.length < 3) {   // 긋지 않는 단어는 배우기만 한다
                learner.record(w);
                continue;
            }
            List<String> extra = null;
            if (learner != null) {
                learner.apply(dec);
                extra = learner.extra;
                learner.record(w);   // 그은 뒤(맞으면 그대로, 틀리면 고쳐서) 쓴 말로 배운다
            }
            int kn = keys.keys(w, seq);
            if (kn < 0) continue;
            total++;
            if (kn < 2) {
                single++;
                continue;
            }
            if (!dict.contains(w) && (extra == null || !extra.contains(w))) {
                oov++;
                continue;
            }
            for (int i = 1; i < kn; i++) {
                double segMm = Math.hypot((keys.keyX(seq[i]) - keys.keyX(seq[i - 1])) * keyW, (keys.keyY(seq[i]) - keys.keyY(seq[i - 1])) * keyH);
                pathMm += segMm;
                strokeMs += 30 + 16 * Math.sqrt(segMm);   // 곡선 손 모형의 구간 시간 (보통 빠르기)
            }
            syllables += w.length();
            float[][] g = gesture(keys, seq, kn, u, keyW, keyH, rnd);
            long t0 = System.nanoTime();
            List<GlideDecoder.Candidate> r = dec.decode(g[0], g[1], g[0].length, keys, dict, extra, wp[1], 3);
            times[nt++] = System.nanoTime() - t0;
            scored += dec.scored;
            int rank = -1;
            for (int i = 0; i < r.size(); i++) if (r.get(i).word.equals(w)) rank = i;
            int bucket = Math.min(kn, 12);
            int[] b = byLen.computeIfAbsent(bucket, k -> new int[2]);
            b[0]++;
            if (rank == 0) {
                top1++;
                b[1]++;
            } else if (rank > 0) {
                fixCost += TAP_FIX_S;
            } else {
                fixCost += REDO_S;
            }
            if (rank >= 0) top3++;
            if (rank != 0 && !r.isEmpty()) {   // 1위가 키 차례까지 같은 말이면 자취로는 가를 수 없다 (접은 글자: 거·꺼·커)
                int kn2 = keys.keys(r.get(0).word, seq2);
                if (kn2 == kn && Arrays.equals(seq, 0, kn, seq2, 0, kn)) {
                    tied++;
                    if (showTies) System.out.println("  같은 키\t" + w + "\t" + r.get(0).word + "\t" + wp[1] + "\t" + r);
                }
            }
            if (rank != 0 && fails.size() < show) fails.add(w + (wp[1] != null ? " (앞: " + wp[1] + ")" : "") + " → " + r);
        }
        int n = total - oov - single;
        Arrays.sort(times, 0, nt);
        double avg = 0;
        for (int i = 0; i < nt; i++) avg += times[i];
        avg = nt == 0 ? 0 : avg / nt / 1e6;
        System.out.printf(Locale.ROOT, "[%s] 단어 %d (사전에 없는 말 %d = %.1f%%, 키 하나뿐인 말 %d)%n", u.name, total, oov,
                100.0 * oov / Math.max(1, total), single);
        System.out.printf(Locale.ROOT, "  바로 맞음 %.1f%%  세 칸 안 %.1f%%  다시 써야 함 %.1f%%  체감 수정 시간 %.2f초/단어%n",
                100.0 * top1 / Math.max(1, n), 100.0 * top3 / Math.max(1, n), 100.0 * (n - top3) / Math.max(1, n),
                fixCost / Math.max(1, n));
        System.out.printf(Locale.ROOT, "  그을 길이(키 가운데를 이은 선) 단어당 %.1fmm, 글자당 %.1fmm%n", pathMm / Math.max(1, n),
                pathMm / Math.max(1, syllables));
        System.out.printf(Locale.ROOT, "  긋는 시간(곡선 손 모형, 보통 빠르기) 단어당 %.0fms, 키 차례가 같은 말에 1위를 내줌 %.1f%%%n",
                strokeMs / Math.max(1, n), 100.0 * tied / Math.max(1, n));
        System.out.printf(Locale.ROOT, "  인식 시간 평균 %.1fms  95%% %.1fms  최대 %.1fms  (비용을 잰 단어 평균 %d)%n", avg,
                nt == 0 ? 0 : times[(int) (nt * 0.95)] / 1e6, nt == 0 ? 0 : times[nt - 1] / 1e6, nt == 0 ? 0 : scored / nt);
        StringBuilder sb = new StringBuilder("  키 수별 바로 맞음:");
        for (int k = 2; k <= 12; k++) {
            int[] b = byLen.get(k);
            if (b != null) sb.append(String.format(Locale.ROOT, " %d%s:%.0f%%(%d)", k, k == 12 ? "+" : "", 100.0 * b[1] / b[0], b[0]));
        }
        System.out.println(sb);
        for (String f : fails) System.out.println("    " + f);
    }

    /** 키 차례 seq[0..kn)를 그은 자취 (키 단위 x[], y[]). */
    static float[][] gesture(GlideKeys keys, int[] seq, int kn, User u, float keyW, float keyH, Random rnd) {
        return curveSim ? curveGesture(keys, seq, kn, u, keyW, keyH, rnd) : lineGesture(keys, seq, kn, u, keyW, keyH, rnd);
    }

    /**
     * 다른 손 모형: 겨눈 곳 사이를 곧게 긋되 구간마다 min-jerk로 빨라졌다 느려지고(모서리에서 머뭇거린다), 가로보다 세로로 1.3배
     * 더 흩어지며, 첫 키는 더 정확히 누르고(탭처럼), 손을 떼기 전에 그은 쪽으로 0~2mm 지나친다. 다듬기는 하지 않는다.
     */
    static float[][] lineGesture(GlideKeys keys, int[] seq, int kn, User u, float keyW, float keyH, Random rnd) {
        float bx = (float) rnd.nextGaussian() * u.bias, by = (float) rnd.nextGaussian() * u.bias;
        float[] tx = new float[kn], ty = new float[kn];
        for (int i = 0; i < kn; i++) {
            float s = i == 0 ? 0.6f : 1f;
            tx[i] = keys.keyX(seq[i]) * keyW + (float) rnd.nextGaussian() * u.sigma * 0.85f * s + bx * s;
            ty[i] = keys.keyY(seq[i]) * keyH + (float) rnd.nextGaussian() * u.sigma * 1.15f * s + by * s;
        }
        List<float[]> pts = new ArrayList<>();
        float dt = 1000f / 120f;
        for (int i = 0; i + 1 < kn; i++) {
            float len = (float) Math.hypot(tx[i + 1] - tx[i], ty[i + 1] - ty[i]);
            float ms = (40f + 14f * (float) Math.sqrt(len)) / u.speed;
            int steps = Math.max(2, Math.round(ms / dt));
            for (int st = 0; st < steps; st++) {
                float t = st / (float) steps;
                float e = t * t * t * (10 - 15 * t + 6 * t * t);
                // 빠른 사용자는 모서리를 곧장 다음 키 쪽으로 질러간다: 구간 끝 무렵 다음 구간 쪽으로 조금 당긴다
                float cut = i + 2 < kn ? (u.smooth / 20f) * Math.max(0, t - 0.7f) / 0.3f : 0;
                float nx = i + 2 < kn ? tx[i + 2] - tx[i + 1] : 0, ny = i + 2 < kn ? ty[i + 2] - ty[i + 1] : 0;
                pts.add(new float[]{tx[i] + e * (tx[i + 1] - tx[i]) + cut * nx * 0.3f, ty[i] + e * (ty[i + 1] - ty[i]) + cut * ny * 0.3f});
            }
        }
        float lx = tx[kn - 1], ly = ty[kn - 1];
        float dx = tx[kn - 1] - tx[kn - 2], dy = ty[kn - 1] - ty[kn - 2], dl = (float) Math.hypot(dx, dy);
        float over = rnd.nextFloat() * 2f * u.speed;
        pts.add(new float[]{lx, ly});
        if (dl > 0) pts.add(new float[]{lx + dx / dl * over, ly + dy / dl * over});
        float[] x = new float[pts.size()], y = new float[pts.size()];
        for (int i = 0; i < x.length; i++) {
            x[i] = (pts.get(i)[0] + (float) rnd.nextGaussian() * 0.2f) / keyW;
            y[i] = (pts.get(i)[1] + (float) rnd.nextGaussian() * 0.2f) / keyH;
        }
        return new float[][]{x, y};
    }

    static float[][] curveGesture(GlideKeys keys, int[] seq, int kn, User u, float keyW, float keyH, Random rnd) {
        float bx = (float) rnd.nextGaussian() * u.bias, by = (float) rnd.nextGaussian() * u.bias;
        float[] tx = new float[kn + 2], ty = new float[kn + 2];
        for (int i = 0; i < kn; i++) {
            tx[i + 1] = keys.keyX(seq[i]) * keyW + (float) rnd.nextGaussian() * u.sigma + bx;
            ty[i + 1] = keys.keyY(seq[i]) * keyH + (float) rnd.nextGaussian() * u.sigma + by;
        }
        tx[0] = tx[1];
        ty[0] = ty[1];
        tx[kn + 1] = tx[kn];
        ty[kn + 1] = ty[kn];
        List<float[]> pts = new ArrayList<>();
        float dt = 1000f / 120f;
        for (int i = 1; i < kn; i++) {
            float len = (float) Math.hypot(tx[i + 1] - tx[i], ty[i + 1] - ty[i]);
            float ms = (30f + 16f * (float) Math.sqrt(len)) / u.speed * (0.85f + 0.3f * rnd.nextFloat());
            int steps = Math.max(2, Math.round(ms / dt));
            for (int s = 0; s < steps; s++) {
                float t = s / (float) steps;
                pts.add(catmull(tx, ty, i, t));
            }
        }
        pts.add(new float[]{tx[kn], ty[kn]});
        // 이동 평균 (양 끝은 그 자리를 늘려 붙인다): 빨리 그을수록 모서리가 깎인다
        int n = pts.size(), h = u.smooth / 2;
        float[] x = new float[n], y = new float[n];
        for (int i = 0; i < n; i++) {
            float sx = 0, sy = 0;
            int c = 0;
            for (int k = i - h; k <= i + h; k++) {
                float[] p = pts.get(Math.max(0, Math.min(n - 1, k)));
                sx += p[0];
                sy += p[1];
                c++;
            }
            x[i] = (sx / c + (float) rnd.nextGaussian() * 0.25f) / keyW;
            y[i] = (sy / c + (float) rnd.nextGaussian() * 0.25f) / keyH;
        }
        return new float[][]{x, y};
    }

    private static float[] catmull(float[] x, float[] y, int i, float t) {
        float t2 = t * t, t3 = t2 * t;
        float a = -0.5f * t3 + t2 - 0.5f * t, b = 1.5f * t3 - 2.5f * t2 + 1f, c = -1.5f * t3 + 2f * t2 + 0.5f * t,
                d = 0.5f * t3 - 0.5f * t2;
        return new float[]{a * x[i - 1] + b * x[i] + c * x[i + 1] + d * x[i + 2], a * y[i - 1] + b * y[i] + c * y[i + 1] + d * y[i + 2]};
    }
}
