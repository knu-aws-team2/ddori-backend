package com.knuawsteam2.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class AuthServiceTest {

    @Autowired
    AuthService authService;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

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
}
