package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RegionMatcherTest {

    @Test
    void 같은_지역이면_받는다() {
        assertThat(RegionMatcher.matches("대구광역시 북구", "대구광역시 북구")).isTrue();
    }

    @Test
    void 쉼표_앞뒤_공백이_있는_실제_표기도_토큰으로_나눠_비교한다() {
        assertThat(RegionMatcher.matches("경기도 부천시 원미구 ,경기도 부천시 소사구 ", "경기도 부천시")).isTrue();
    }

    @Test
    void 시도_전체와_시도_단독_알림은_그_시도의_아이가_받는다() {
        assertThat(RegionMatcher.matches("대구광역시 전체", "대구광역시 북구")).isTrue();
        assertThat(RegionMatcher.matches("대구광역시", "대구광역시 북구")).isTrue();
    }

    @Test
    void 아이_지역보다_알림이_더_세부여도_받는다() {
        assertThat(RegionMatcher.matches("경기도 화성시 만세구 향남읍", "경기도 화성시")).isTrue();
        assertThat(RegionMatcher.matches("경상북도 포항시 북구 두호동", "경상북도 포항시")).isTrue();
    }

    @Test
    void 세종은_중복된_시도_이름을_보정해서_비교한다() {
        assertThat(RegionMatcher.matches("세종특별자치시 세종특별자치시 가람동", "세종특별자치시")).isTrue();
        assertThat(RegionMatcher.matches("세종특별자치시", "세종특별자치시")).isTrue();
    }

    @Test
    void 옛_시도_이름은_새_이름으로_바꿔_비교한다() {
        assertThat(RegionMatcher.matches("전라북도 전주시 완산구", "전북특별자치도 전주시")).isTrue();
        assertThat(RegionMatcher.matches("강원도 춘천시", "강원특별자치도 춘천시")).isTrue();
        assertThat(RegionMatcher.matches("광주광역시 광산구", "전남광주통합특별시 광산구")).isTrue();
        assertThat(RegionMatcher.matches("전라남도 전체", "전남광주통합특별시 고흥군")).isTrue();
    }

    @Test
    void 알림에_지역이_여러_개면_하나라도_맞으면_받는다() {
        assertThat(RegionMatcher.matches("서울특별시 강남구 역삼동,부산광역시 북구", "부산광역시 북구")).isTrue();
    }

    @Test
    void 글자_일부만_겹치는_구는_받지_않는다() {
        assertThat(RegionMatcher.matches("부산광역시 강서구", "부산광역시 서구")).isFalse();
    }

    @Test
    void 다른_시도나_다른_시군구는_받지_않는다() {
        assertThat(RegionMatcher.matches("부산광역시 북구", "대구광역시 북구")).isFalse();
        assertThat(RegionMatcher.matches("경상북도 전체", "대구광역시 북구")).isFalse();
        assertThat(RegionMatcher.matches("경기도 화성시 동탄구", "경기도 수원시")).isFalse();
    }

    @Test
    void 알림이_잡음이거나_비어_있으면_받지_않는다() {
        assertThat(RegionMatcher.matches("임진강", "경기도 파주시")).isFalse();
        assertThat(RegionMatcher.matches("", "대구광역시 북구")).isFalse();
        assertThat(RegionMatcher.matches(null, "대구광역시 북구")).isFalse();
    }

    @Test
    void 아이_지역이_없거나_비어_있으면_받지_않는다() {
        assertThat(RegionMatcher.matches("대구광역시 북구", null)).isFalse();
        assertThat(RegionMatcher.matches("대구광역시 북구", " ")).isFalse();
    }

    @Test
    void 전체만_있는_토큰은_빈_지역이라_받지_않는다() {
        assertThat(RegionMatcher.matches("전체", "대구광역시 북구")).isFalse();
    }
}
