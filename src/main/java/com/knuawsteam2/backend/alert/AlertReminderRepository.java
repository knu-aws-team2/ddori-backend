package com.knuawsteam2.backend.alert;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlertReminderRepository extends JpaRepository<AlertReminder, Long> {

    List<AlertReminder> findAllByAlertId(Long alertId);

    boolean existsByAlertId(Long alertId);

    List<AlertReminder> findAllByAlertIdInAndChildIdIn(Collection<Long> alertIds, Collection<Long> childIds);

    @Query("select r from AlertReminder r join fetch r.child c join fetch c.guardian where r.alert.id = :alertId")
    List<AlertReminder> findAllWithGuardianByAlertId(@Param("alertId") Long alertId);
}
