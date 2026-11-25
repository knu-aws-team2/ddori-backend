package com.knuawsteam2.backend.training;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrainingLessonRepository extends JpaRepository<TrainingLesson, Long> {

    List<TrainingLesson> findAllByOrderBySectionIdAscStepAsc();

    List<TrainingLesson> findAllBySectionIdOrderByStepAsc(Long sectionId);
}
