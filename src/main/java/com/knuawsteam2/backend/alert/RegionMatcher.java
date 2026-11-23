package com.knuawsteam2.backend.alert;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 재난 알림의 수신 지역 문자열(RCPTN_RGN_NM)이 아이 지역에 해당하는지 비교한다.
 * 단어 단위로 앞부분이 같으면 같은 지역으로 본다. 상태가 없는 순수 함수다.
 */
final class RegionMatcher {

    private static final String ALL = "전체";
    private static final String SEJONG = "세종특별자치시";
    private static final Map<String, String> PROVINCE_ALIASES = Map.of(
            "강원도", "강원특별자치도",
            "전라북도", "전북특별자치도",
            "광주광역시", "전남광주통합특별시",
            "전라남도", "전남광주통합특별시");

    private RegionMatcher() {
    }

    static boolean matches(String alertRegionName, String childRegionName) {
        if (alertRegionName == null || childRegionName == null) {
            return false;
        }
        List<String> child = words(childRegionName);
        if (child.isEmpty()) {
            return false;
        }
        for (String token : alertRegionName.split(",")) {
            List<String> alert = words(token);
            if (!alert.isEmpty() && isPrefixEitherWay(alert, child)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> words(String region) {
        String trimmed = region.trim();
        if (trimmed.isEmpty()) {
            return List.of();
        }
        List<String> words = new ArrayList<>(List.of(trimmed.split("\\s+")));
        if (ALL.equals(words.get(words.size() - 1))) {
            words.remove(words.size() - 1);
        }
        if (words.isEmpty()) {
            return words;
        }
        words.set(0, PROVINCE_ALIASES.getOrDefault(words.get(0), words.get(0)));
        if (words.size() >= 2 && SEJONG.equals(words.get(0)) && SEJONG.equals(words.get(1))) {
            words.remove(1);
        }
        return words;
    }

    private static boolean isPrefixEitherWay(List<String> a, List<String> b) {
        List<String> shorter = a.size() <= b.size() ? a : b;
        List<String> longer = shorter == a ? b : a;
        return longer.subList(0, shorter.size()).equals(shorter);
    }
}
