package com.knuawsteam2.backend.alert;

import java.util.List;

/** 재난문자를 아이가 읽을 수 있게 바꾼 문장과 단어 풀이. */
public record EasyMessage(String sentence, List<Term> terms) {
}
