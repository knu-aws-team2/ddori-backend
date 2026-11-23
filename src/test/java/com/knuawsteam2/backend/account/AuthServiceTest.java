package com.knuawsteam2.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class AuthServiceTest {

    @Autowired
    AuthService authService;

    @MockitoSpyBean
    GuardianRepository guardianRepository;

    @MockitoSpyBean
    PasswordEncoder passwordEncoder;

    @Autowired
    JwtDecoder jwtDecoder;

    @Test
    void 가입하면_보호자가_저장되고_비밀번호는_해시로_저장된다() {
        Long id = authService.signup(new SignupRequest("parent01", "password123", "김보호"));

        Guardian saved = guardianRepository.findById(id).orElseThrow();
        assertThat(saved.getLoginId()).isEqualTo("parent01");
        assertThat(saved.getName()).isEqualTo("김보호");
        assertThat(saved.getPassword()).isNotEqualTo("password123");
        assertThat(passwordEncoder.matches("password123", saved.getPassword())).isTrue();
    }

    @Test
    void 이미_있는_아이디로_가입하면_예외가_발생한다() {
        authService.signup(new SignupRequest("parent01", "password123", "김보호"));

        assertThatThrownBy(() -> authService.signup(new SignupRequest("parent01", "other-password", "이보호")))
                .isInstanceOf(DuplicateLoginIdException.class);
    }

    @Test
    void 동시_가입으로_중복_확인을_통과해도_UNIQUE_제약_위반은_중복_아이디_예외가_된다() {
        authService.signup(new SignupRequest("parent01", "password123", "김보호"));
        // 다른 요청이 중복 확인을 먼저 통과한 상황을 흉내 낸다.
        doReturn(false).when(guardianRepository).existsByLoginId("parent01");

        assertThatThrownBy(() -> authService.signup(new SignupRequest("parent01", "other-password", "이보호")))
                .isInstanceOf(DuplicateLoginIdException.class);
    }

    @Test
    void 아이디_중복이_아닌_DB_오류는_중복_아이디_예외로_바꾸지_않는다() {
        // PostgreSQL은 문자열 안의 NUL 문자를 거부한다. 검증은 통과하지만 저장할 때 실패한다.
        SignupRequest request = new SignupRequest("parent01", "password123", "김\u0000");

        assertThatThrownBy(() -> authService.signup(request))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 요청의_toString에는_비밀번호_원문이_없다() {
        SignupRequest request = new SignupRequest("parent01", "password123", "김보호");

        assertThat(request.toString()).doesNotContain("password123");
    }

    @Test
    void 아이디와_비밀번호가_맞으면_보호자_id와_역할이_담긴_토큰을_발급한다() {
        Long id = authService.signup(new SignupRequest("parent01", "password123", "김보호"));

        LoginResponse response = authService.login(new LoginRequest("parent01", "password123"));

        Jwt jwt = jwtDecoder.decode(response.accessToken());
        assertThat(jwt.getSubject()).isEqualTo(String.valueOf(id));
        assertThat(jwt.getClaimAsString(JwtIssuer.ROLE_CLAIM)).isEqualTo("GUARDIAN");
        assertThat(response.expiresIn()).isEqualTo(24 * 60 * 60);
    }

    @Test
    void 없는_아이디로_로그인하면_예외가_발생한다() {
        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody01", "password123")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void 없는_아이디로_로그인해도_비밀번호_비교를_한_번_해서_응답_시간으로_가입_여부가_드러나지_않는다() {
        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody01", "password123")))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(passwordEncoder).matches(eq("password123"), anyString());
    }

    @Test
    void 비밀번호가_틀리면_없는_아이디와_같은_예외가_발생한다() {
        authService.signup(new SignupRequest("parent01", "password123", "김보호"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("parent01", "wrong-password")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void 로그인_요청의_toString에는_비밀번호_원문이_없다() {
        LoginRequest request = new LoginRequest("parent01", "password123");

        assertThat(request.toString()).doesNotContain("password123");
    }
}
