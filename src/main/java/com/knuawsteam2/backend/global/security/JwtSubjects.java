package com.knuawsteam2.backend.global.security;

import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * 토큰의 sub에서 사용자 id를 꺼낸다. 컨트롤러마다 따로 파싱하지 않고 여기에 모은다.
 */
public final class JwtSubjects {

    private JwtSubjects() {
    }

    /**
     * sub가 숫자가 아니면 서버 오류(500)가 아니라 다시 로그인해야 하는 상황(401)으로 본다.
     */
    public static Long userId(Jwt jwt) {
        try {
            return Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
    }
}
