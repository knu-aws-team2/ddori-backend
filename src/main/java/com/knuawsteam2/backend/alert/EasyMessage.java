package com.knuawsteam2.backend.alert;

import java.util.List;

/** 재난문자를 아이가 읽을 수 있게 바꾼 문장과 단어 풀이. */
public record EasyMessage(String sentence, List<Term> terms) {

    /** 저장용 복사본. 앞뒤 공백을 없애고 안쪽 공백 덩어리는 한 칸으로 줄인다. 검사기가 보는 형태와 같다. */
    public EasyMessage normalized() {
        List<Term> cleaned = terms == null ? null : terms.stream()
                .map(term -> new Term(clean(term.word()), clean(term.meaning())))
                .toList();
        return new EasyMessage(clean(sentence), cleaned);
    }

    private static String clean(String text) {
        return text == null ? null : text.replaceAll("\\s+", " ").trim();
    }
}
