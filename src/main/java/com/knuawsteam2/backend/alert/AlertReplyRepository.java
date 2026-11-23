package com.knuawsteam2.backend.alert;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertReplyRepository extends JpaRepository<AlertReply, Long> {

    Optional<AlertReply> findByChildIdAndAlertId(Long childId, Long alertId);
}
