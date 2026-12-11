package com.alternative_studios.newswipe.translate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 번역할 언어 고르기. 원문 언어는 언제나 번역 엔진이 감지하고, 사용자는 옮길 언어만 고른다. 설정에서 즐겨찾는 언어를
 * 몇 개 골라 두면 번역 줄의 언어 버튼을 누를 때마다 그 언어들을 차례로 오간다.
 *
 * <p>설정에는 즐겨찾는 언어를 쉼표로 이어 저장한다 ("EN-US,JA,KO"). 예전 판의 '내 언어'·'번역할 언어'만 있으면
 * 번역할 언어, 내 언어 차례로 옮겨 담는다 ({@link #parse}).
 */
public final class TranslateTargets {
    private TranslateTargets() {
    }

    /**
     * 저장된 즐겨찾는 언어. stored가 null이면(아직 고른 적이 없다) 예전 설정의 번역할 언어·내 언어를 쓴다.
     * 모르는 코드와 겹치는 코드는 빼고, 남는 것이 없으면 기본값이다. 늘 하나 이상이다.
     */
    public static List<String> parse(String stored, String legacyMine, String legacyTheirs) {
        List<String> out = new ArrayList<>();
        if (stored != null) {
            for (String c : stored.split(",")) add(out, c.trim());
        } else {
            add(out, TranslateLanguages.orDefault(legacyTheirs, TranslateLanguages.DEFAULT_THEIRS));
            add(out, TranslateLanguages.orDefault(legacyMine, TranslateLanguages.DEFAULT_MINE));
        }
        if (out.isEmpty()) {
            out.add(TranslateLanguages.DEFAULT_THEIRS);
            out.add(TranslateLanguages.DEFAULT_MINE);
        }
        return Collections.unmodifiableList(out);
    }

    private static void add(List<String> out, String code) {
        if (TranslateLanguages.isKnown(code) && !out.contains(code)) out.add(code);
    }

    /** 설정에 저장할 꼴. */
    public static String join(List<String> favorites) {
        return String.join(",", favorites);
    }

    /** 지금 옮길 언어: 저장된 것이 즐겨찾기에 있으면 그것, 아니면 첫 번째 즐겨찾는 언어. */
    public static String current(String stored, List<String> favorites) {
        return stored != null && favorites.contains(stored) ? stored : favorites.get(0);
    }

    /** 언어 버튼을 누르면: 다음 즐겨찾는 언어 (끝이면 처음으로). */
    public static String next(String current, List<String> favorites) {
        int i = favorites.indexOf(current);
        return favorites.get((i + 1) % favorites.size());
    }

    /**
     * 설정의 체크 목록(codes 차례, checked)을 반영한 새 즐겨찾기. 이미 있던 언어는 그 차례를 지키고, 새로 고른 언어는 뒤에 붙인다.
     * 하나도 고르지 않았으면 null.
     */
    public static List<String> apply(List<String> old, String[] codes, boolean[] checked) {
        List<String> picked = new ArrayList<>();
        for (int i = 0; i < codes.length; i++) if (checked[i]) picked.add(codes[i]);
        if (picked.isEmpty()) return null;
        List<String> out = new ArrayList<>();
        for (String c : old) if (picked.contains(c)) out.add(c);
        for (String c : picked) if (!out.contains(c)) out.add(c);
        return Collections.unmodifiableList(out);
    }

    /**
     * 언어 버튼의 글: "→ EN" 꼴. 즐겨찾기에 같은 언어의 다른 지역·글자 체계가 함께 있으면 (영국·미국 영어) 가릴 수 있게
     * 코드를 다 쓴다 ("→ EN-GB").
     */
    public static String label(String target, List<String> favorites) {
        String base = TranslateLanguages.base(target);
        for (String f : favorites) {
            if (!f.equals(target) && TranslateLanguages.base(f).equals(base)) return "→ " + target;
        }
        return "→ " + base;
    }

    /** 설정 줄에 보일 즐겨찾는 언어 이름들. */
    public static String names(List<String> favorites) {
        StringBuilder b = new StringBuilder();
        for (String f : favorites) {
            if (b.length() > 0) b.append(", ");
            b.append(TranslateLanguages.name(f));
        }
        return b.toString();
    }
}
