package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.JwtProperties;
import com.knuawsteam2.backend.global.security.Role;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final String LOGIN_ID_UNIQUE_CONSTRAINT = "uk_guardian_login_id";

    private final GuardianRepository guardianRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtIssuer jwtIssuer;
    private final JwtProperties jwtProperties;

    // 없는 아이디로 로그인할 때 비교할 해시. 실제 비밀번호 비교와 걸리는 시간을 맞추려고 쓴다.
    private final String dummyPasswordHash;

    public AuthService(GuardianRepository guardianRepository, PasswordEncoder passwordEncoder,
            JwtIssuer jwtIssuer, JwtProperties jwtProperties) {
        this.guardianRepository = guardianRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtIssuer = jwtIssuer;
        this.jwtProperties = jwtProperties;
        this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
    }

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

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        // 아이디가 없으면 비밀번호가 틀렸을 때와 같은 예외를 던진다.
        // 이때도 비밀번호 비교를 한 번 해서, 응답 시간으로 가입 여부가 드러나지 않게 한다.
        Guardian guardian = guardianRepository.findByLoginId(request.loginId()).orElse(null);
        if (guardian == null) {
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            throw new InvalidCredentialsException();
        }

        // 저장된 해시와 입력한 비밀번호를 비교한다. 해시를 풀지 않고, 입력값을 같은 방식으로 해시해 비교한다.
        if (!passwordEncoder.matches(request.password(), guardian.getPassword())) {
            throw new InvalidCredentialsException();
        }

        String accessToken = jwtIssuer.issueAccessToken(guardian.getId(), Role.GUARDIAN);
        return new LoginResponse(accessToken, jwtProperties.expiryOf(Role.GUARDIAN).toSeconds());
    }
}
