package com.knuawsteam2.backend.training;

import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrainingLessonCompletionRepository extends JpaRepository<TrainingLessonCompletion, Long> {

    /** 레슨 엔티티 전체를 읽지 않고 완료한 레슨 id 집합만 바로 조회한다. */
    @Query("SELECT c.lesson.id FROM TrainingLessonCompletion c WHERE c.child.id = :childId")
    Set<Long> findCompletedLessonIdsByChildId(@Param("childId") Long childId);

    /** 완료한 레슨마다 소속 섹션 id를 조회해 전체·섹션별 완료 레슨 수를 한 번에 집계한다. */
    @Query("SELECT c.lesson.section.id FROM TrainingLessonCompletion c WHERE c.child.id = :childId")
    List<Long> findCompletedSectionIdsByChildId(@Param("childId") Long childId);

    /** 섹션마다 아이가 레슨을 마지막으로 끝낸 시각을 한 번에 조회한다. 끝낸 레슨이 없는 섹션은 결과에 없다. */
    @Query("""
            SELECT new com.knuawsteam2.backend.training.SectionLastCompletion(c.lesson.section.id, MAX(c.completedAt))
            FROM TrainingLessonCompletion c
            WHERE c.child.id = :childId
            GROUP BY c.lesson.section.id
            """)
    List<SectionLastCompletion> findLastCompletionsByChildId(@Param("childId") Long childId);

    /** 아이의 누적 총 포인트를 완료 기록의 pointsEarned 합산으로 계산한다. */
    @Query("SELECT COALESCE(SUM(c.pointsEarned), 0) FROM TrainingLessonCompletion c WHERE c.child.id = :childId")
    int sumPointsEarnedByChildId(@Param("childId") Long childId);
}
