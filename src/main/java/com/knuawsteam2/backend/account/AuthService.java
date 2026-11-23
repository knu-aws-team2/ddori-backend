package com.knuawsteam2.backend.account;

import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String LOGIN_ID_UNIQUE_CONSTRAINT = "uk_guardian_login_id";

    private final GuardianRepository guardianRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public Long signup(SignupRequest request) {
        // 같은 아이디가 이미 있으면 DuplicateLoginIdException을 던진다.
        String loginId = request.loginId();
        if (guardianRepository.existsByLoginId(loginId)) {
            throw new DuplicateLoginIdException();
        }
        // 비밀번호 원문을 해시로 바꾼다.
        String password = request.password();
        String encodedPassword = passwordEncoder.encode(password);

        // Guardian을 만들어 저장하고, 저장된 보호자의 id를 돌려준다.
        Guardian guardian = new Guardian(loginId, encodedPassword, request.name());

        try {
            // 동시 가입으로 위 중복 확인을 둘 다 통과하면 DB의 UNIQUE 제약이 막는다.
            // 커밋 시점이 아니라 여기서 예외가 나도록 바로 flush한다.
            Guardian saved = guardianRepository.saveAndFlush(guardian);
            return saved.getId();
        } catch (DataIntegrityViolationException e) {
            // 아이디 UNIQUE 제약 위반만 중복 아이디로 바꾸고, 다른 DB 오류는 그대로 던진다.
            if (isLoginIdUniqueViolation(e)) {
                throw new DuplicateLoginIdException(e);
            }
            throw e;
        }
    }

    private boolean isLoginIdUniqueViolation(DataIntegrityViolationException e) {
        for (Throwable cause = e.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                return LOGIN_ID_UNIQUE_CONSTRAINT.equalsIgnoreCase(violation.getConstraintName());
            }
        }
        return false;
    }
}
