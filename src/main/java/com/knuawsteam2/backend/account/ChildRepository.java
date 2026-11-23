package com.knuawsteam2.backend.account;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChildRepository extends JpaRepository<Child, Long> {

    // 메서드 이름의 GuardianId는 child.guardian.id를 뜻한다. → WHERE guardian_id = ? ORDER BY id
    List<Child> findAllByGuardianIdOrderByIdAsc(Long guardianId);

    boolean existsByLinkCode(String linkCode);
}
