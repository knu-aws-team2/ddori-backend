package com.knuawsteam2.backend.training;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrainingLessonRepository extends JpaRepository<TrainingLesson, Long> {

    List<TrainingLesson> findAllByOrderBySectionIdAscStepAsc();

    List<TrainingLesson> findAllBySectionIdOrderByStepAsc(Long sectionId);

    /** 섹션의 마지막 단계 번호. 레슨이 없으면 0이다. */
    @Query("SELECT COALESCE(MAX(l.step), 0) FROM TrainingLesson l WHERE l.section.id = :sectionId")
    int findMaxStepBySectionId(@Param("sectionId") Long sectionId);

    @Query("SELECT l FROM TrainingLesson l JOIN FETCH l.section WHERE l.id = :id")
    Optional<TrainingLesson> findWithSectionById(@Param("id") Long id);
}
