package com.knuawsteam2.backend.alert;

import java.util.Map;

/**
 * 변환 결과를 못 쓸 때 보여 주는 재난 종류별 기본 문장.
 */
public final class FallbackSentences {

    private static final String SUFFIX = " 가까운 어른과 함께 안내를 확인해요.";
    private static final String DEFAULT = "재난 알림이 왔어요.";
    private static final String AIR = "공기가 많이 나쁘다는 알림이 왔어요.";

    private static final Map<String, String> BY_TYPE = Map.ofEntries(
            Map.entry("지진", "땅이 흔들리는 지진 알림이 왔어요."),
            Map.entry("지진해일", "바닷물이 크게 밀려올 수 있다는 알림이 왔어요."),
            Map.entry("태풍", "아주 센 바람과 비를 몰고 오는 태풍 알림이 왔어요."),
            Map.entry("호우", "비가 아주 많이 온다는 알림이 왔어요."),
            Map.entry("홍수", "물이 넘칠 수 있다는 알림이 왔어요."),
            Map.entry("강풍", "바람이 아주 세게 분다는 알림이 왔어요."),
            Map.entry("대설", "눈이 아주 많이 온다는 알림이 왔어요."),
            Map.entry("한파", "날씨가 아주 춥다는 알림이 왔어요."),
            Map.entry("폭염", "날씨가 아주 덥다는 알림이 왔어요."),
            Map.entry("화재", "불이 났다는 알림이 왔어요."),
            Map.entry("산불", "산에 불이 났다는 알림이 왔어요."),
            Map.entry("산사태", "산에서 흙이 무너질 수 있다는 알림이 왔어요."),
            Map.entry("미세먼지", AIR),
            Map.entry("황사", AIR),
            Map.entry("감염병", "병이 퍼지고 있다는 알림이 왔어요."));

    private FallbackSentences() {
    }

    public static String of(String disasterType) {
        String key = disasterType == null ? "" : disasterType.trim();
        return BY_TYPE.getOrDefault(key, DEFAULT) + SUFFIX;
    }
}
