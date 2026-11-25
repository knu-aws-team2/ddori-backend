package com.knuawsteam2.backend.account;

import java.util.regex.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yml의 admin 설정을 담는다. 값은 환경변수 ADMIN_LOGIN_ID, ADMIN_PASSWORD로 넣는다.
 * 둘 다 비면 관리자를 만들지 않는다. 하나만 있거나 형식이 틀리면 서버를 띄우지 않는다.
 *
 * @param loginId  관리자 아이디 (가입 규칙과 같은 소문자, 숫자 4~20자)
 * @param password 관리자 비밀번호 원문 (공백 없는 출력 가능 ASCII 8~64자)
 */
@ConfigurationProperties("admin")
public record AdminProperties(String loginId, String password) {

    private static final Pattern LOGIN_ID_PATTERN = Pattern.compile("^[a-z0-9]{4,20}$");
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^[\\x21-\\x7E]{8,64}$");

    public AdminProperties {
        loginId = blankToNull(loginId);
        password = blankToNull(password);
        if (loginId == null && password == null) {
            // 꺼진 상태
        } else if (loginId == null || password == null) {
            throw new IllegalStateException(
                    "관리자 설정은 ADMIN_LOGIN_ID와 ADMIN_PASSWORD를 둘 다 넣거나 둘 다 비워야 합니다.");
        } else {
            // 메시지에 값 자체는 넣지 않는다.
            if (!LOGIN_ID_PATTERN.matcher(loginId).matches()) {
                throw new IllegalStateException("ADMIN_LOGIN_ID는 영문 소문자와 숫자 4~20자여야 합니다.");
            }
            if (!PASSWORD_PATTERN.matcher(password).matches()) {
                throw new IllegalStateException("ADMIN_PASSWORD는 공백 없는 영문, 숫자, 특수문자 8~64자여야 합니다.");
            }
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    public boolean enabled() {
        return loginId != null;
    }

    @Override
    public String toString() {
        return "AdminProperties[loginId=" + loginId + ", password=[PROTECTED]]";
    }
}
