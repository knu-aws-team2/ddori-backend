package com.knuawsteam2.backend.push;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.alert.ReplyStatus;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class PushMessageFactoryTest {

    @Test
    void 새_재난_알림_아이용_페이로드를_만든다() {
        PushPayload payload = PushMessageFactory.alertReceivedForChild(12L);

        assertThat(payload.type()).isEqualTo("alert-received");
        assertThat(payload.alertId()).isEqualTo(12L);
        assertThat(payload.title()).isEqualTo("재난 알림이 왔어요");
        assertThat(payload.body()).isEqualTo("눌러서 할 일을 확인해요.");
        assertThat(payload.url()).isEqualTo("/child");
    }

    @Test
    void 새_재난_알림_보호자용_페이로드는_아이_수에_맞게_문구를_만든다() {
        PushPayload single = PushMessageFactory.alertReceivedForGuardian(12L, List.of("김아이"));
        PushPayload multiple = PushMessageFactory.alertReceivedForGuardian(12L, List.of("김아이", "김동생", "김막내"));

        assertThat(single.type()).isEqualTo("alert-received");
        assertThat(single.body()).isEqualTo("김아이에게 재난 알림이 갔어요.");
        assertThat(single.url()).isEqualTo("/guardian");

        assertThat(multiple.body()).isEqualTo("김아이 외 2명에게 재난 알림이 갔어요.");
    }

    @Test
    void 아이_응답_페이로드는_받침에_맞게_조사를_붙인다() {
        PushPayload safe = PushMessageFactory.replyChangedForGuardian(12L, 7L, "김아이", ReplyStatus.SAFE);
        PushPayload help = PushMessageFactory.replyChangedForGuardian(12L, 7L, "김동생", ReplyStatus.HELP);

        assertThat(safe.type()).isEqualTo("reply-changed");
        assertThat(safe.body()).isEqualTo("김아이가 \"괜찮아요\"를 눌렀어요.");
        assertThat(safe.url()).isEqualTo("/guardian");

        assertThat(help.body()).isEqualTo("김동생이 \"도와줘요\"를 눌렀어요.");
    }

    @Test
    void 재알림_페이로드를_만든다() {
        PushPayload child = PushMessageFactory.noResponseForChild(12L);
        PushPayload guardian = PushMessageFactory.noResponseForGuardian(12L, 7L, "김아이");
        PushPayload guardianBatchim = PushMessageFactory.noResponseForGuardian(12L, 7L, "지민");

        assertThat(child.type()).isEqualTo("no-response");
        assertThat(child.title()).isEqualTo("아직 대답하지 않았어요");
        assertThat(child.body()).isEqualTo("괜찮은지 알려 줘요.");
        assertThat(child.url()).isEqualTo("/child");

        assertThat(guardian.type()).isEqualTo("no-response");
        assertThat(guardian.body()).isEqualTo("김아이가 아직 응답하지 않았어요.");
        assertThat(guardian.url()).isEqualTo("/guardian");
        assertThat(guardianBatchim.body()).isEqualTo("지민이 아직 응답하지 않았어요.");
    }

    @Test
    void 이름_끝_글자가_한글이_아니면_이가를_함께_쓴다() {
        assertThat(PushMessageFactory.noResponseForGuardian(12L, 7L, "Tom").body())
                .isEqualTo("Tom(이)가 아직 응답하지 않았어요.");
        assertThat(PushMessageFactory.replyChangedForGuardian(12L, 7L, "민준2", ReplyStatus.SAFE).body())
                .isEqualTo("민준2(이)가 \"괜찮아요\"를 눌렀어요.");
    }

    @Test
    void 아이별로_보내는_보호자_푸시에만_childId_를_담는다() {
        assertThat(PushMessageFactory.replyChangedForGuardian(12L, 7L, "김아이", ReplyStatus.SAFE).childId())
                .isEqualTo(7L);
        assertThat(PushMessageFactory.noResponseForGuardian(12L, 7L, "김아이").childId()).isEqualTo(7L);

        // 보호자 새 알림은 보호자마다 한 번 묶어 보내고, 아이 푸시는 기기마다 주인이 하나라 담지 않는다.
        assertThat(PushMessageFactory.alertReceivedForGuardian(12L, List.of("김아이", "김동생")).childId()).isNull();
        assertThat(PushMessageFactory.alertReceivedForChild(12L).childId()).isNull();
        assertThat(PushMessageFactory.noResponseForChild(12L).childId()).isNull();
    }

    @Test
    void childId_가_없으면_JSON_에서_키를_뺀다() {
        JsonMapper mapper = JsonMapper.builder().build();

        assertThat(mapper.writeValueAsString(PushMessageFactory.noResponseForGuardian(12L, 7L, "김아이")))
                .contains("\"childId\":7");
        assertThat(mapper.writeValueAsString(PushMessageFactory.noResponseForChild(12L)))
                .doesNotContain("childId");
    }
}
