package com.knuawsteam2.backend.alert;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DisasterAlertRepository extends JpaRepository<DisasterAlert, Long> {

    Optional<DisasterAlert> findBySerialNumber(String serialNumber);
}
