package com.knuawsteam2.backend.training;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 섹션은 시드 데이터로 고정되므로 읽기 메서드만 열어 둔다. */
public interface TrainingSectionRepository extends Repository<TrainingSection, Long> {

    List<TrainingSection> findAllByOrderByDisplayOrderAsc();

    Optional<TrainingSection> findById(Long id);

    Optional<TrainingSection> findByCode(String code);

    /**
     * 섹션 행을 잠그고 id를 돌려준다. 같은 섹션에 레슨을 동시에 저장해도 step을 차례로 정해 겹치지 않게 한다.
     * 섹션은 @Immutable 이라 JPA 잠금(@Lock)을 쓸 수 없어서 SQL로 행만 잠근다.
     */
    @Query(value = "SELECT id FROM training_section WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Long> lockById(@Param("id") Long id);
}
