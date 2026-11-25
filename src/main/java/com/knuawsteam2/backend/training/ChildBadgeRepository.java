package com.knuawsteam2.backend.training;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChildBadgeRepository extends JpaRepository<ChildBadge, Long> {

    boolean existsByChildIdAndBadgeId(Long childId, Long badgeId);

    @Query("SELECT cb FROM ChildBadge cb JOIN FETCH cb.badge WHERE cb.child.id = :childId ORDER BY cb.earnedAt ASC")
    List<ChildBadge> findAllWithBadgeByChildId(@Param("childId") Long childId);
}
