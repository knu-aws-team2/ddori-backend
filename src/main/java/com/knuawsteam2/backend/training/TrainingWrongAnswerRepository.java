package com.knuawsteam2.backend.training;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrainingWrongAnswerRepository extends JpaRepository<TrainingWrongAnswer, Long> {

    List<TrainingWrongAnswer> findAllByChildIdAndQuestionIdIn(Long childId, Collection<Long> questionIds);

    List<TrainingWrongAnswer> findAllByChildIdOrderByLastWrongAtDesc(Long childId);
}
