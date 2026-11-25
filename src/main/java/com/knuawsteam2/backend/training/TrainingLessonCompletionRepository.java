package com.knuawsteam2.backend.training;

import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrainingLessonCompletionRepository extends JpaRepository<TrainingLessonCompletion, Long> {

    /** 레슨 엔티티 전체를 읽지 않고 완료한 레슨 id 집합만 바로 조회한다. */
    @Query("SELECT c.lesson.id FROM TrainingLessonCompletion c WHERE c.child.id = :childId")
    Set<Long> findCompletedLessonIdsByChildId(@Param("childId") Long childId);

    /** 아이의 누적 총 포인트를 완료 기록의 pointsEarned 합산으로 계산한다. */
    @Query("SELECT COALESCE(SUM(c.pointsEarned), 0) FROM TrainingLessonCompletion c WHERE c.child.id = :childId")
    int sumPointsEarnedByChildId(@Param("childId") Long childId);
}
