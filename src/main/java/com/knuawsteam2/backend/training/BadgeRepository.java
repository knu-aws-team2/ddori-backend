package com.knuawsteam2.backend.training;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BadgeRepository extends JpaRepository<Badge, Long> {

    Optional<Badge> findByCode(String code);

    Optional<Badge> findBySectionId(Long sectionId);

    List<Badge> findAllByOrderByIdAsc();
}
