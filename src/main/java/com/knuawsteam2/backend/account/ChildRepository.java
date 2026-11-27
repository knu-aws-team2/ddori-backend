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
    // 재발급에 쓴다. 그 줄을 잠가서, 보호자가 버튼을 두 번 눌러도 한 요청씩 차례로 코드를 바꾼다.
    // 그래서 마지막에 받은 응답의 코드가 DB에 남은 코드가 된다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Child> findForUpdateByIdAndGuardianId(Long id, Long guardianId);

    // 내 아이인지만 확인한다. 조회 API에서 쓰므로 위 메서드와 달리 줄을 잠그지 않는다.
    boolean existsByIdAndGuardianId(Long id, Long guardianId);

    // 내 아이를 잠그지 않고 찾는다. 확인만이 아니라 아이 정보(지역 등)도 필요한 조회 API에서 쓴다.
    Optional<Child> findByIdAndGuardianId(Long id, Long guardianId);

    // 지역이 있는 아이 전부. 재알림 대상을 고를 때 쓴다.
    List<Child> findAllByRegionNameIsNotNull();

    boolean existsByLinkCode(String linkCode);

    // SELECT ... FOR UPDATE. 같은 코드로 동시에 로그인하면 한 요청이 끝날 때까지 다른 요청은 기다린다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Child> findByLinkCode(String linkCode);

    // SELECT ... FOR UPDATE. 같은 아이의 응답 저장을 차례로 처리한다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Child> findForUpdateById(Long id);
}
