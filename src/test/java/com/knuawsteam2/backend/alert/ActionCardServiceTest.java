package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

/**
 * Flyway 초기 데이터가 들어간 실제 DB로 서비스를 확인한다.
 * 서비스는 @DataJpaTest가 띄우지 않으므로 @Import로 직접 넣는다.
 */
@DataJpaTest
@Import({TestcontainersConfiguration.class, ActionCardService.class})
class ActionCardServiceTest {

    @Autowired
    ActionCardService actionCardService;

    @Test
    void 지진이면_지진_카드를_step_순서로_돌려준다() {
        List<ActionCardResponse> cards = actionCardService.getCards("지진");

        assertThat(cards).extracting(ActionCardResponse::step).containsExactly(1, 2, 3, 4);
        assertThat(cards.getFirst().text()).isEqualTo("책상 밑으로 들어가 다리를 잡아요");
        assertThat(cards.getLast().text()).isEqualTo("운동장처럼 넓은 곳으로 가요");
    }

    @Test
    void 호우와_태풍은_같은_비물_카드를_돌려준다() {
        List<ActionCardResponse> heavyRain = actionCardService.getCards("호우");
        List<ActionCardResponse> typhoon = actionCardService.getCards("태풍");

        assertThat(heavyRain).hasSize(4);
        assertThat(typhoon).isEqualTo(heavyRain);
    }

    @Test
    void 대응표에_없는_재난_종류는_빈_목록이다() {
        assertThat(actionCardService.getCards("기타")).isEmpty();
        assertThat(actionCardService.getCards("미세먼지")).isEmpty();
        assertThat(actionCardService.getCards("")).isEmpty();
    }

    @Test
    void 재난_종류가_null이면_빈_목록이다() {
        assertThat(actionCardService.getCards(null)).isEmpty();
    }

    @Test
    void 재난_종류_앞뒤_공백은_무시한다() {
        assertThat(actionCardService.getCards(" 화재 ")).hasSize(4);
    }
}
