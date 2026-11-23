package com.knuawsteam2.backend.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 카드 데이터는 Flyway 초기 데이터(R__seed_action_cards.sql)로 들어간다.
 * 그래서 테스트에서 따로 저장하지 않고, 초기 데이터가 들어간 DB를 그대로 읽는다.
 */
@DataJpaTest
@Import(TestcontainersConfiguration.class)
class ActionCardRepositoryTest {

    @Autowired
    ActionCardRepository actionCardRepository;

    @Autowired
    ActionCardGroupDisasterTypeRepository disasterTypeRepository;

    @Autowired
    TestEntityManager entityManager;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void 지진은_지진_묶음에_붙어_있고_카드가_step_순서로_나온다() {
        ActionCardGroup group = disasterTypeRepository.findById("지진").orElseThrow().getCardGroup();

        List<ActionCard> cards = actionCardRepository.findAllByCardGroupIdOrderByStepAsc(group.getId());

        assertThat(group.getCode()).isEqualTo("EARTHQUAKE");
        assertThat(cards).extracting(ActionCard::getStep).containsExactly(1, 2, 3, 4, 5, 6);
        assertThat(cards.getFirst().getSentence()).isEqualTo("흔들리면 책상 밑으로 들어가 책상 다리를 꼭 잡아요.");
    }

    @Test
    void 호우_홍수_태풍_산사태는_같은_비물_묶음이다() {
        List<String> codes = List.of("호우", "홍수", "태풍", "산사태").stream()
                .map(type -> disasterTypeRepository.findById(type).orElseThrow().getCardGroup().getCode())
                .toList();

        assertThat(codes).containsOnly("WATER");
    }

    @Test
    void 대응표에_없는_재난_종류는_비어_있다() {
        assertThat(disasterTypeRepository.findById("기타")).isEmpty();
        assertThat(disasterTypeRepository.findById("미세먼지")).isEmpty();
    }

    @Test
    void 모든_카드에_아이_문장과_근거_원문과_출처가_있다() {
        List<ActionCard> cards = entityManager.getEntityManager()
                .createQuery("SELECT c FROM ActionCard c", ActionCard.class)
                .getResultList();

        assertThat(cards).hasSize(31);
        assertThat(cards).allSatisfy(card -> {
            assertThat(card.getSentence()).isNotBlank();
            assertThat(card.getSourceQuote()).isNotBlank();
            assertThat(card.getSourceUrl()).startsWith("https://www.safekorea.go.kr/");
        });
    }

    @Test
    void 한_묶음에_같은_step의_카드를_두_장_넣을_수_없다() {
        // 엔티티는 읽기 전용이라 SQL로 직접 넣어 DB 제약(uk_action_card_group_step)을 확인한다.
        Long groupId = jdbcTemplate.queryForObject(
                "SELECT id FROM action_card_group WHERE code = 'EARTHQUAKE'", Long.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO action_card (group_id, step, sentence, source_quote, source_url) VALUES (?, 1, 'a', 'b', 'c')",
                groupId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 한_재난_종류를_두_묶음에_붙일_수_없다() {
        Long fireGroupId = jdbcTemplate.queryForObject(
                "SELECT id FROM action_card_group WHERE code = 'FIRE'", Long.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO action_card_group_disaster_type (disaster_type, group_id) VALUES ('지진', ?)",
                fireGroupId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
