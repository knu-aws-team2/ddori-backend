package com.knuawsteam2.backend.training;

import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** 섹션은 시드 데이터로 고정되므로 읽기 메서드만 열어 둔다. */
public interface TrainingSectionRepository extends Repository<TrainingSection, Long> {

    List<TrainingSection> findAllByOrderByDisplayOrderAsc();

    Optional<TrainingSection> findById(Long id);

    Optional<TrainingSection> findByCode(String code);
}
