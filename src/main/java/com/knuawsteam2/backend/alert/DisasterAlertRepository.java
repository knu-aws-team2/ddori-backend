package com.knuawsteam2.backend.alert;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DisasterAlertRepository extends JpaRepository<DisasterAlert, Long> {

    Optional<DisasterAlert> findBySerialNumber(String serialNumber);

    List<DisasterAlert> findAllByIssuedAtGreaterThanEqualOrderByIssuedAtDescIdDesc(Instant since);

    List<DisasterAlert> findTop20BySerialNumberStartingWithOrderByIssuedAtDescIdDesc(String prefix);
}
