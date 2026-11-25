package com.knuawsteam2.backend.training;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BadgeRepository extends JpaRepository<Badge, Long> {

    Optional<Badge> findByCode(String code);

    Optional<Badge> findBySectionId(Long sectionId);

    List<Badge> findAllByOrderByIdAsc();

    /** 배지와 연결된 섹션(없으면 null)을 한 번에 조회한다. */
    @Query("SELECT b FROM Badge b LEFT JOIN FETCH b.section ORDER BY b.id ASC")
    List<Badge> findAllWithSectionOrderByIdAsc();
}
