package com.alternative_studios.newswipe.suggest;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 영어 사전은 소문자만 담는다. 늘 대문자로 시작하는 잘 알려진 고유명사(언어·국적, 나라·도시, 요일·달, 명절, 종교)와
 * 대명사 I를 바른 꼴로 바꾼다.
 *
 * <p>소문자로도 흔히 쓰는 말은 넣지 않는다: march·may·august(달), china(도자기), turkey(칠면조), polish(광택제),
 * jordan, chad, apple, god, internet 등.
 */
public final class EnglishCase {
    private EnglishCase() {}

    private static final String[] WORDS = {
            // 대명사 I
            "I", "I'm", "I'll", "I've", "I'd",
            // 언어·국적·민족
            "English", "Korean", "Koreans", "Japanese", "Chinese", "French", "German", "Germans", "Spanish", "Italian",
            "Italians", "Russian", "Russians", "American", "Americans", "British", "European", "Europeans", "Asian",
            "Asians", "African", "Africans", "Canadian", "Canadians", "Australian", "Australians", "Indian", "Indians",
            "Mexican", "Mexicans", "Brazilian", "Dutch", "Swedish", "Portuguese", "Arabic", "Arab", "Arabs",
            "Vietnamese", "Thai", "Greek", "Turkish", "Irish", "Scottish", "Latin", "Hebrew", "Hindi", "Persian",
            "Filipino", "Indonesian", "Egyptian", "Israeli", "Iranian", "Ukrainian", "Norwegian", "Danish", "Finnish",
            "Swiss", "Austrian", "Belgian", "Hungarian", "Czech", "Roman", "Romans", "Hispanic", "Latino", "Welsh",
            // 대륙·나라·지역
            "Korea", "Japan", "America", "Europe", "Asia", "Africa", "Canada", "Australia", "India", "Mexico",
            "Brazil", "France", "Germany", "Spain", "Italy", "Russia", "England", "Britain", "Ireland", "Scotland",
            "Wales", "Sweden", "Norway", "Denmark", "Finland", "Netherlands", "Holland", "Belgium", "Switzerland",
            "Austria", "Poland", "Ukraine", "Greece", "Portugal", "Egypt", "Israel", "Iran", "Iraq", "Afghanistan",
            "Pakistan", "Vietnam", "Thailand", "Singapore", "Malaysia", "Indonesia", "Philippines", "Taiwan",
            "Argentina", "Chile", "Peru", "Colombia", "Cuba", "Antarctica", "Atlantic", "Pacific",
            "California", "Texas", "Florida", "Hawaii", "Alaska", "Virginia", "Washington", "Oregon", "Ohio",
            "Michigan", "Illinois", "Arizona", "Nevada", "Colorado", "Massachusetts", "Pennsylvania", "Carolina",
            // 도시
            "London", "Paris", "Tokyo", "Seoul", "Busan", "Beijing", "Shanghai", "Osaka", "Kyoto", "York", "Boston",
            "Chicago", "Seattle", "Toronto", "Vancouver", "Sydney", "Melbourne", "Berlin", "Rome", "Madrid", "Moscow",
            "Hollywood", "Manhattan", "Brooklyn", "Vegas", "Angeles", "Francisco", "Dubai", "Bangkok",
            // 요일·달
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday",
            "January", "February", "April", "June", "July", "September", "October", "November", "December",
            // 명절·종교
            "Christmas", "Easter", "Halloween", "Thanksgiving", "Christian", "Christians", "Christianity", "Muslim",
            "Muslims", "Islam", "Islamic", "Jewish", "Buddhist", "Buddhism", "Catholic", "Protestant", "Bible",
            "Jesus", "Christ", "Allah", "Buddha",
            // 잘 알려진 이름
            "Disney", "Microsoft", "Amazon", "Netflix", "Google", "YouTube", "Facebook", "Instagram", "iPhone", "iPad",
            "Samsung", "Android", "Spotify",
    };

    private static final Map<String, String> PROPER = new HashMap<>();
    static {
        for (String w : WORDS) PROPER.put(w.toLowerCase(Locale.ROOT), w);
    }

    /** 소문자로 쓴 word의 고유명사 꼴 (english → English, i'm → I'm). 고유명사가 아니거나 이미 대문자가 섞였으면 null. */
    public static String proper(String word) {
        if (word == null || word.isEmpty()) return null;
        for (int i = 0; i < word.length(); i++) if (Character.isUpperCase(word.charAt(i))) return null;
        String p = PROPER.get(word);
        if (p == null) {
            // 소유격: korea's → Korea's
            int q = word.lastIndexOf('\'');
            if (q > 0 && word.endsWith("'s")) {
                String base = PROPER.get(word.substring(0, q));
                if (base != null) return base + word.substring(q);
            }
        }
        return p;
    }

    /** word가 고유명사면 그 꼴로, 아니면 그대로. */
    public static String apply(String word) {
        String p = proper(word);
        return p != null ? p : word;
    }
}
