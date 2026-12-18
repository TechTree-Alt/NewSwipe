package com.alternative_studios.newswipe;

import java.util.ArrayList;
import java.util.List;

/**
 * 글자 키 설정 '밀기'의 '밀어서 기호 입력': 고를 수 있는 값의 이름과, 고른 값의 설명.
 * 다른 기능과 같은 방향을 쓰면 기호가 먼저라, 겹치는 기능마다 무엇이 바뀌는지와 어떻게 하면 되는지를 덧붙인다.
 * <ul>
 *   <li>쌍자음·이중모음 '아래로 밀기' (아래로 밀기를 고를 때): 기호가 먼저. 두 번 누르기·길게 누르기로 바꾸라고 알린다.</li>
 *   <li>'영어 자판 아래로 밀어 대문자 입력' (아래로 밀기를 고를 때): 기호가 먼저. 위로 밀기를 고르라고 알린다.</li>
 *   <li>'위로 밀어서 추천 단어 입력'의 글자 키·한 손가락으로 밀기의 같은 방향: 기호가 있는 키는 기호가 먼저 (따로 안내하지 않는다).</li>
 *   <li>쌍자음·이중모음 '길게 누르기': 길게 누르기 맨 앞의 쌍자음·이중모음이 아니라 그 뒤에 정해 둔 첫 번째 기호를 입력한다.</li>
 * </ul>
 */
final class SwipeSymbolNote {
    private SwipeSymbolNote() {
    }

    /** 드롭다운에 보일 이름 (Prefs.SWIPE_SYMBOL_* 차례). */
    static String[] modes() {
        return new String[]{L.t("사용 안 함", "Off"), L.t("위로 밀기", "Swipe up"), L.t("아래로 밀기", "Swipe down")};
    }

    /** 고른 값의 설명과 겹치는 기능 안내. 사용 안 함이면 빈 글. */
    static String text(Prefs prefs, int mode) {
        if (mode != Prefs.SWIPE_SYMBOL_UP && mode != Prefs.SWIPE_SYMBOL_DOWN) return "";
        boolean up = mode == Prefs.SWIPE_SYMBOL_UP;
        List<String> lines = new ArrayList<>();
        lines.add(up
                ? L.t("글자 키를 위로 밀면 그 키의 길게 누르기 '기호 입력'에 정한 첫 번째 기호를 입력합니다. "
                        + "키마다 정해 둔 위로 밀기 글자보다 먼저 입력되고, 길게 누르기가 '연속 입력'이나 '없음'인 키는 원래 밀기 설정을 따릅니다.",
                        "Swipe a letter key up to type the first symbol set in its long press. "
                        + "This comes before the swipe-up character set for each key. Keys whose long press is 'Repeat' or 'None' keep their own swipe settings.")
                : L.t("글자 키를 아래로 밀면 그 키의 길게 누르기 '기호 입력'에 정한 첫 번째 기호를 입력합니다. "
                        + "키마다 정해 둔 아래로 밀기 글자보다 먼저 입력되고, 길게 누르기가 '연속 입력'이나 '없음'인 키는 원래 밀기 설정을 따릅니다.",
                        "Swipe a letter key down to type the first symbol set in its long press. "
                        + "This comes before the swipe-down character set for each key. Keys whose long press is 'Repeat' or 'None' keep their own swipe settings."));
        if (!up) {
            boolean consonant = prefs.swipeDownConsonant(), vowel = prefs.swipeDownVowel();
            if (consonant || vowel) {
                String ko = consonant && vowel ? "쌍자음/이중모음" : consonant ? "쌍자음" : "이중모음";
                String en = consonant && vowel ? "double consonant / Y-vowel" : consonant ? "double consonant" : "Y-vowel";
                lines.add(L.t("아래로 밀면 " + ko + " 대신 기호가 입력됩니다. " + ko + " 입력을 두 번 누르기 또는 길게 누르기로 변경해 주세요.",
                        "Swiping down types the symbol instead of the " + en + ". Change " + en + " input to double tap or long press."));
            }
            if (prefs.englishSwipeUpper()) {
                lines.add(L.t("영어 자판에서 아래로 밀면 대문자 대신 기호가 입력됩니다. '영어 자판 아래로 밀어 대문자 입력'을 쓰려면 '위로 밀기'로 변경해 주세요.",
                        "On the English keyboard, swiping down types the symbol instead of the capital. To use 'Swipe down for capitals', change this to 'Swipe up'."));
            }
        }
        boolean longConsonant = prefs.longPressConsonant(), longVowel = prefs.longPressVowel();
        if (longConsonant || longVowel) {
            String ko = longConsonant && longVowel ? "쌍자음·이중모음" : longConsonant ? "쌍자음" : "이중모음";
            String en = longConsonant && longVowel ? "double consonants and Y-vowels" : longConsonant ? "double consonants" : "Y-vowels";
            lines.add(L.t(ko + "을 길게 눌러 입력하는 키는 밀면 " + ko + " 뒤에 정해 둔 첫 번째 기호가 입력됩니다.",
                    "On keys that type " + en + " on long press, swiping types the first symbol you set after it."));
        }
        return String.join("\n", lines);
    }
}
