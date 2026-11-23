package com.knuawsteam2.backend.alert;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/**
 * 행동 카드 묶음. 예: 지진, 비·물, 불, 더위
 * 데이터는 Flyway 초기 데이터(R__seed_action_cards.sql)로만 넣는다. 애플리케이션은 읽기만 한다.
 */
@Entity
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ActionCardGroup {

    // 초기 데이터가 넣을 때 DB가 번호를 매긴다. 애플리케이션이 새로 저장하지 않으므로 @GeneratedValue를 두지 않는다.
    @Id
    private Long id;

    // 초기 데이터와 코드에서 묶음을 가리키는 이름. 예: EARTHQUAKE
    private String code;

    private String name;
}
