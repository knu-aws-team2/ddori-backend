package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GuardianService {

    private final GuardianRepository guardianRepository;

    @Transactional(readOnly = true)
    public GuardianResponse getGuardian(Long guardianId) {
        // 토큰은 유효한데 계정이 없으면 다시 로그인해야 하는 상황으로 보고 401을 돌려준다.
        Guardian guardian = guardianRepository.findById(guardianId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
        return GuardianResponse.from(guardian);
    }
}
