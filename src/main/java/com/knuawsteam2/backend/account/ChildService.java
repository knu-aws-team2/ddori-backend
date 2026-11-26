package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChildService {

    // 연결 코드는 짧게 둔다. 길수록 남이 코드를 맞혀 볼 시간이 늘어난다.
    static final Duration LINK_CODE_TTL = Duration.ofMinutes(10);

    // 이미 쓰이는 코드와 겹치면 다시 뽑는다. 100만 개 중에서 뽑으므로 여러 번 겹칠 일은 거의 없다.
    private static final int MAX_LINK_CODE_ATTEMPTS = 5;

    private final ChildRepository childRepository;
    private final GuardianRepository guardianRepository;
    private final LinkCodeGenerator linkCodeGenerator;

    @Transactional
    public ChildCreateResponse createChild(Long guardianId, ChildCreateRequest request) {
        // 토큰은 유효한데 보호자 계정이 없으면 GuardianService와 같이 401로 본다.
        Guardian guardian = guardianRepository.findById(guardianId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));

        Child child = new Child(guardian, request.name(), request.regionName().trim());
        issueNewLinkCode(child);

        Child saved = childRepository.save(child);
        return ChildCreateResponse.from(saved);
    }

    /**
     * 아이 기기를 바꾸거나 코드가 만료됐을 때 새 코드를 발급한다. 이전 코드는 바로 못 쓰게 된다.
     */
    @Transactional
    public LinkCodeResponse reissueLinkCode(Long guardianId, Long childId) {
        Child child = childRepository.findForUpdateByIdAndGuardianId(childId, guardianId)
                .orElseThrow(ChildNotFoundException::new);

        // 조회한 엔티티의 값만 바꾼다. 트랜잭션이 끝날 때 변경 감지로 UPDATE된다.
        issueNewLinkCode(child);
        return LinkCodeResponse.from(child);
    }

    /**
     * 경로의 아이가 이 보호자의 아이인지 확인한다. 보호자가 아이 정보를 조회하는 API에서 먼저 부른다.
     * 없는 아이와 남의 아이는 둘 다 404(CHILD_NOT_FOUND)다.
     */
    @Transactional(readOnly = true)
    public void checkOwnChild(Long guardianId, Long childId) {
        if (!childRepository.existsByIdAndGuardianId(childId, guardianId)) {
            throw new ChildNotFoundException();
        }
    }

    @Transactional(readOnly = true)
    public List<ChildResponse> getChildren(Long guardianId) {
        return childRepository.findAllByGuardianIdOrderByIdAsc(guardianId).stream()
                .map(ChildResponse::from)
                .toList();
    }

    private void issueNewLinkCode(Child child) {
        child.issueLinkCode(newLinkCode(), Instant.now().plus(LINK_CODE_TTL));
    }

    private String newLinkCode() {
        for (int attempt = 0; attempt < MAX_LINK_CODE_ATTEMPTS; attempt++) {
            String code = linkCodeGenerator.generate();
            if (!childRepository.existsByLinkCode(code)) {
                return code;
            }
        }
        // 여기까지 오면 코드가 거의 다 쓰인 비정상 상황이다. 500으로 응답하고 로그를 남긴다.
        // 알려진 한계: 두 요청이 거의 동시에 같은 코드를 뽑으면 둘 다 위 검사를 통과하고,
        // 한쪽이 uk_child_link_code 위반으로 500이 난다. PostgreSQL은 제약 위반이 나면 트랜잭션 전체가
        // 중단돼 같은 트랜잭션 안에서 다시 뽑을 수 없고, 확률이 아주 낮아서(100만 분의 1 수준) 그대로 둔다.
        throw new IllegalStateException("겹치지 않는 연결 코드를 만들지 못했어요.");
    }
}
