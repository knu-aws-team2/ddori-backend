package com.knuawsteam2.backend.alert;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlertReplyRepository extends JpaRepository<AlertReply, Long> {

    Optional<AlertReply> findByChildIdAndAlertId(Long childId, Long alertId);

    // 보호자 화면이 알림 여러 건과 아이 여러 명의 응답을 한 번에 읽는다.
    List<AlertReply> findAllByAlertIdInAndChildIdIn(Collection<Long> alertIds, Collection<Long> childIds);

    // 보호자 스트림 리스너용. 트랜잭션 밖에서 읽어도 아이와 보호자를 바로 쓸 수 있게 함께 가져온다.
    @Query("select r from AlertReply r join fetch r.child c join fetch c.guardian "
            + "where c.id = :childId and r.alert.id = :alertId")
    Optional<AlertReply> findWithGuardianByChildIdAndAlertId(@Param("childId") Long childId,
                                                             @Param("alertId") Long alertId);
}
