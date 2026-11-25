package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.security.JwtIssuer;
import com.knuawsteam2.backend.global.security.JwtProperties;
import com.knuawsteam2.backend.global.security.Role;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAuthService {

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtIssuer jwtIssuer;
    private final JwtProperties jwtProperties;

    // 없는 아이디로 로그인할 때 비교할 해시. 실제 비밀번호 비교와 걸리는 시간을 맞추려고 쓴다.
    private final String dummyPasswordHash;

    public AdminAuthService(AdminRepository adminRepository, PasswordEncoder passwordEncoder,
            JwtIssuer jwtIssuer, JwtProperties jwtProperties) {
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtIssuer = jwtIssuer;
        this.jwtProperties = jwtProperties;
        this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        // 아이디가 없어도 비밀번호가 틀렸을 때와 같은 예외를 던지고, 비교도 한 번 해서 응답 시간 차이를 줄인다.
        Admin admin = adminRepository.findByLoginId(request.loginId()).orElse(null);
        if (admin == null) {
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            throw new InvalidCredentialsException();
        }

        if (!passwordEncoder.matches(request.password(), admin.getPassword())) {
            throw new InvalidCredentialsException();
        }

        String accessToken = jwtIssuer.issueAccessToken(admin.getId(), Role.ADMIN);
        return new LoginResponse(accessToken, jwtProperties.expiryOf(Role.ADMIN).toSeconds());
    }
}
