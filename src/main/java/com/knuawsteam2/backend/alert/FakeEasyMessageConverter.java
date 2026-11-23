package com.knuawsteam2.backend.alert;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 외부 호출 없이 기본 문장과 작은 단어 사전으로 결과를 만드는 변환기. 로컬과 테스트에서 쓴다.
 */
public class FakeEasyMessageConverter implements EasyMessageConverter {

    private static final int MAX_TERMS = 5;

    private static final Map<String, String> DICTIONARY = new LinkedHashMap<>();

    static {
        DICTIONARY.put("낙하물", "위에서 떨어지는 물건");
        DICTIONARY.put("대피", "위험한 곳에서 안전한 곳으로 피하는 것");
        DICTIONARY.put("여진", "큰 지진 뒤에 이어서 오는 작은 지진");
        DICTIONARY.put("규모", "지진의 세기를 나타내는 값");
        DICTIONARY.put("침수", "물에 잠기는 것");
        DICTIONARY.put("산사태", "산에서 흙과 돌이 무너져 내리는 것");
        DICTIONARY.put("호우", "비가 아주 많이 오는 것");
    }

    @Override
    public EasyMessage convert(DisasterMessage message) {
        String original = message.message() == null ? "" : message.message();
        List<Term> terms = new ArrayList<>();
        for (Map.Entry<String, String> entry : DICTIONARY.entrySet()) {
            if (terms.size() == MAX_TERMS) {
                break;
            }
            if (original.contains(entry.getKey())) {
                terms.add(new Term(entry.getKey(), entry.getValue()));
            }
        }
        return new EasyMessage(FallbackSentences.of(message.disasterType()), terms);
    }

    @Override
    public String name() {
        return "fake";
    }
}
