package com.knuawsteam2.backend.training;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrainingLessonRepository extends JpaRepository<TrainingLesson, Long> {

    List<TrainingLesson> findAllByOrderBySectionIdAscStepAsc();

    List<TrainingLesson> findAllBySectionIdOrderByStepAsc(Long sectionId);

    @Query("SELECT l FROM TrainingLesson l JOIN FETCH l.section WHERE l.id = :id")
    Optional<TrainingLesson> findWithSectionById(@Param("id") Long id);
}
