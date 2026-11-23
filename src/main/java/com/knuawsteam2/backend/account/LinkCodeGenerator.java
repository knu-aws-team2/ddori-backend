package com.knuawsteam2.backend.account;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * 아이 로그인에 쓰는 6자리 숫자 코드를 만든다. (000000 ~ 999999)
 * 코드를 맞혀서 남의 아이로 로그인하지 못하게, 예측하기 어려운 SecureRandom을 쓴다.
 */
@Component
public class LinkCodeGenerator {

    private static final int CODE_BOUND = 1_000_000;

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        // 앞자리가 0이어도 6자리가 되게 채운다. (예: 42 → "000042")
        return String.format("%06d", random.nextInt(CODE_BOUND));
    }
}
