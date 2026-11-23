package com.knuawsteam2.backend.alert;

import java.util.List;
import org.springframework.data.repository.Repository;

/**
 * 행동 카드 조회. 카드는 Flyway 초기 데이터로만 바뀌므로 저장·삭제 메서드가 없는 Repository를 상속한다.
 */
public interface ActionCardRepository extends Repository<ActionCard, Long> {

    // 메서드 이름의 CardGroupId는 actionCard.cardGroup.id를 뜻한다. → WHERE group_id = ? ORDER BY step
    List<ActionCard> findAllByCardGroupIdOrderByStepAsc(Long cardGroupId);
}
