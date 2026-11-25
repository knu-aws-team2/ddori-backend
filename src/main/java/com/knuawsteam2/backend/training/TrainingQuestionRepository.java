package com.knuawsteam2.backend.training;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrainingQuestionRepository extends JpaRepository<TrainingQuestion, Long> {

    List<TrainingQuestion> findAllByLessonIdOrderByQuestionOrderAsc(Long lessonId);
}
