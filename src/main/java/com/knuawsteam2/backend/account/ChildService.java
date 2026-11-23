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

        Child child = new Child(guardian, request.name());
        child.issueLinkCode(newLinkCode(), Instant.now().plus(LINK_CODE_TTL));

        Child saved = childRepository.save(child);
        return ChildCreateResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ChildResponse> getChildren(Long guardianId) {
        return childRepository.findAllByGuardianIdOrderByIdAsc(guardianId).stream()
                .map(ChildResponse::from)
                .toList();
    }

    private String newLinkCode() {
        for (int attempt = 0; attempt < MAX_LINK_CODE_ATTEMPTS; attempt++) {
            String code = linkCodeGenerator.generate();
            if (!childRepository.existsByLinkCode(code)) {
                return code;
            }
        }
        // 여기까지 오면 코드가 거의 다 쓰인 비정상 상황이다. 500으로 응답하고 로그를 남긴다.
        throw new IllegalStateException("겹치지 않는 연결 코드를 만들지 못했어요.");
    }
}
