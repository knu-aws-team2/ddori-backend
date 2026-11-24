package com.knuawsteam2.backend.alert;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertReplyRepository extends JpaRepository<AlertReply, Long> {

    Optional<AlertReply> findByChildIdAndAlertId(Long childId, Long alertId);

    // 보호자 화면이 알림 여러 건과 아이 여러 명의 응답을 한 번에 읽는다.
    List<AlertReply> findAllByAlertIdInAndChildIdIn(Collection<Long> alertIds, Collection<Long> childIds);
}
