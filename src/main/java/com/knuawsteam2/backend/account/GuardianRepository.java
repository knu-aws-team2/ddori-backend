package com.knuawsteam2.backend.account;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GuardianRepository extends JpaRepository<Guardian, Long> {

    boolean existsByLoginId(String loginId);

    Optional<Guardian> findByLoginId(String loginId);
}
