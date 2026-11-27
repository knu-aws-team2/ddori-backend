package com.knuawsteam2.backend.alert;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlertReminderRepository extends JpaRepository<AlertReminder, Long> {

    List<AlertReminder> findAllByAlertId(Long alertId);

    // SELECT ... FOR UPDATE. 같은 알림의 fire 를 차례로 처리해 중복 이벤트와 회차 덮어쓰기를 막는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<AlertReminder> findAllForUpdateByAlertId(Long alertId);

    boolean existsByAlertId(Long alertId);

    Optional<AlertReminder> findByAlertIdAndChildId(Long alertId, Long childId);

    List<AlertReminder> findAllByAlertIdInAndChildIdIn(Collection<Long> alertIds, Collection<Long> childIds);

    // 배포 전에 만들어진 대상도 재알림·수신 이벤트를 보낼 때 등록 시각을 확인한다.
    @Query("""
            select r from AlertReminder r join fetch r.child c join fetch c.guardian
            where r.alert.id = :alertId and r.alert.issuedAt >= c.createdAt
            """)
    List<AlertReminder> findAllWithGuardianByAlertId(@Param("alertId") Long alertId);
}
