package com.knuawsteam2.backend.account;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ChildRepository extends JpaRepository<Child, Long> {

    // 메서드 이름의 GuardianId는 child.guardian.id를 뜻한다. → WHERE guardian_id = ? ORDER BY id
    List<Child> findAllByGuardianIdOrderByIdAsc(Long guardianId);

    // 아이 id와 보호자 id가 둘 다 맞아야 찾는다. 남의 아이는 없는 아이처럼 보인다.
    Optional<Child> findByIdAndGuardianId(Long id, Long guardianId);

    boolean existsByLinkCode(String linkCode);

    // SELECT ... FOR UPDATE. 같은 코드로 동시에 로그인하면 한 요청이 끝날 때까지 다른 요청은 기다린다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Child> findByLinkCode(String linkCode);
}
