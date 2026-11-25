package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class EasyMessagePromptTest {

    private final DisasterMessage message =
            new DisasterMessage("218001", "원문 내용", "대구광역시 북구", "긴급재난", "지진", Instant.now());

    @Test
    void 사용자_입력에는_원문과_재난_종류와_지역만_들어간다() {
        String text = EasyMessagePrompt.userText(message);

        assertThat(text).contains("원문 내용", "지진", "대구광역시 북구");
        assertThat(text).doesNotContain("218001").doesNotContain("긴급재난");
    }

    @Test
    void 원문은_구분자로_감싼다() {
        assertThat(EasyMessagePrompt.userText(message)).contains("<원문>원문 내용</원문>");
    }

    @Test
    void 시스템_지시문에_핵심_제약이_들어간다() {
        String instruction = EasyMessagePrompt.systemInstruction();

        assertThat(instruction).contains("90자 이내", "하나도 빼지 마", "원문에 없는 행동", "\"~해요\" 체");
        assertThat(instruction).doesNotContain("80자");
        assertThat(instruction).contains("중간점(\u00B7)과 긴 줄표(\u2014)는 쓰지 마");
    }
}
