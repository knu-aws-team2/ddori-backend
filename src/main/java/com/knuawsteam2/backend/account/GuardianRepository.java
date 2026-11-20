package com.knuawsteam2.backend.account;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GuardianRepository extends JpaRepository<Guardian, Long> {

    boolean existsByLoginId(String loginId);
}
