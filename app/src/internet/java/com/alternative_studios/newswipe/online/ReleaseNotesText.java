package com.alternative_studios.newswipe.online;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.LeadingMarginSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;

import java.util.List;

/**
 * 릴리스 노트(마크다운)를 대화상자에 보일 글로 만든다. WebView 없이 간단히 꾸민다: 제목은 굵고 조금 크게, 목록은 기호를 앞에 두고
 * 깊이만큼 들여 쓰며 줄이 넘어가도 기호 뒤에 맞추고, 굵게 쓴 곳은 굵게. 링크·이미지·HTML은 글만 남긴다 ({@link Releases#noteLines}).
 */
final class ReleaseNotesText {
    private ReleaseNotesText() {
    }

    /** @param header 노트 위에 둘 글 (없으면 null) */
    static CharSequence build(Context context, String header, String body) {
        List<Releases.NoteLine> lines = Releases.noteLines(body);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (header != null) sb.append(header);
        if (lines.isEmpty()) {
            if (sb.length() > 0) sb.append("\n\n");
            sb.append(com.alternative_studios.newswipe.L.t("변경 사항 설명이 없습니다.", "No release notes."));
            return sb;
        }
        if (sb.length() > 0) sb.append("\n\n");
        float dp = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1, context.getResources().getDisplayMetrics());
        int step = Math.round(16 * dp);
        android.text.TextPaint paint = new android.text.TextPaint();
        paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 15, context.getResources().getDisplayMetrics()));
        for (int i = 0; i < lines.size(); i++) {
            Releases.NoteLine l = lines.get(i);
            int start = sb.length();
            switch (l.kind) {
                case Releases.NoteLine.BLANK:
                    break;
                case Releases.NoteLine.RULE:
                    sb.append("―――");
                    break;
                case Releases.NoteLine.HEADING:
                    sb.append(l.text);
                    sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    sb.setSpan(new RelativeSizeSpan(1.12f), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                default:
                    String prefix = l.marker.isEmpty() ? "" : l.marker + " ";
                    sb.append(prefix).append(l.text);
                    int textStart = start + prefix.length();
                    for (int k = 0; k + 1 < l.bold.length; k += 2) {
                        sb.setSpan(new StyleSpan(Typeface.BOLD), textStart + l.bold[k], textStart + l.bold[k + 1],
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    if (!prefix.isEmpty()) {
                        int first = step * l.depth;
                        int rest = first + Math.round(paint.measureText(prefix));
                        // 문단 꾸밈은 줄 끝(줄바꿈)까지 걸어야 한다
                        int end = i + 1 < lines.size() ? sb.length() + 1 : sb.length();
                        if (i + 1 < lines.size()) sb.append('\n');
                        sb.setSpan(new LeadingMarginSpan.Standard(first, rest), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        continue;
                    }
                    break;
            }
            if (i + 1 < lines.size()) sb.append('\n');
        }
        return sb;
    }
}
