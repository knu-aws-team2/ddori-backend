package com.knuawsteam2.backend.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.AdditionalAnswers;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AdminBootstrapTest {

    private static final String LOGIN_ID = "bootadmin";

    @Autowired
    AdminRepository adminRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    // 컨텍스트가 기동할 때 test 설정(testadmin)으로 만든 부트스트랩 빈
    @Autowired
    AdminBootstrap contextBootstrap;

    @BeforeEach
    void 관리자를_비운다() {
        adminRepository.deleteAll();
    }

    @AfterEach
    void 공유_컨텍스트의_테스트_관리자를_되돌린다() {
        // 컨텍스트는 다른 테스트 클래스와 공유한다. 다른 테스트가 쓰는 testadmin을 다시 만들어 둔다.
        adminRepository.deleteAll();
        contextBootstrap.bootstrap();
    }

    private AdminBootstrap bootstrapWith(String loginId, String password) {
        return new AdminBootstrap(adminRepository, passwordEncoder, new AdminProperties(loginId, password));
    }

    @Test
    void 관리자가_없으면_만든다() {
        AdminBootstrap.Result result = bootstrapWith(LOGIN_ID, "admin-pass1").bootstrap();

        assertThat(result).isEqualTo(AdminBootstrap.Result.CREATED);
        Admin admin = adminRepository.findByLoginId(LOGIN_ID).orElseThrow();
        assertThat(admin.getPassword()).isNotEqualTo("admin-pass1");
        assertThat(passwordEncoder.matches("admin-pass1", admin.getPassword())).isTrue();
    }

    @Test
    void 같은_비밀번호면_그대로_둔다() {
        bootstrapWith(LOGIN_ID, "admin-pass1").bootstrap();
        String hash = adminRepository.findByLoginId(LOGIN_ID).orElseThrow().getPassword();

        AdminBootstrap.Result result = bootstrapWith(LOGIN_ID, "admin-pass1").bootstrap();

        assertThat(result).isEqualTo(AdminBootstrap.Result.UNCHANGED);
        assertThat(adminRepository.findByLoginId(LOGIN_ID).orElseThrow().getPassword()).isEqualTo(hash);
    }

    @Test
    void 비밀번호가_바뀌면_해시만_바꾼다() {
        bootstrapWith(LOGIN_ID, "admin-pass1").bootstrap();
        Long id = adminRepository.findByLoginId(LOGIN_ID).orElseThrow().getId();

        AdminBootstrap.Result result = bootstrapWith(LOGIN_ID, "admin-pass2").bootstrap();

        assertThat(result).isEqualTo(AdminBootstrap.Result.PASSWORD_UPDATED);
        Admin admin = adminRepository.findByLoginId(LOGIN_ID).orElseThrow();
        assertThat(admin.getId()).isEqualTo(id);
        assertThat(passwordEncoder.matches("admin-pass2", admin.getPassword())).isTrue();
        assertThat(passwordEncoder.matches("admin-pass1", admin.getPassword())).isFalse();
        assertThat(adminRepository.count()).isEqualTo(1);
    }

    @Test
    void 꺼져_있으면_아무것도_만들지_않는다() {
        AdminBootstrap.Result result = bootstrapWith("", "").bootstrap();

        assertThat(result).isEqualTo(AdminBootstrap.Result.DISABLED);
        assertThat(adminRepository.count()).isZero();
    }

    @Test
    void 설정을_지워도_이미_만든_관리자는_지우지_않는다() {
        bootstrapWith(LOGIN_ID, "admin-pass1").bootstrap();

        bootstrapWith("", "").bootstrap();

        assertThat(adminRepository.findByLoginId(LOGIN_ID)).isPresent();
    }

    @Test
    void 같은_아이디가_동시에_만들어지면_이미_있는_것으로_본다() {
        adminRepository.saveAndFlush(new Admin(LOGIN_ID, passwordEncoder.encode("admin-pass1")));
        // 다른 서버가 먼저 만든 상황: 조회는 비어 있다고 답하고 저장은 실제 DB의 UNIQUE 제약에 부딪힌다.
        AdminRepository racing = Mockito.mock(AdminRepository.class, AdditionalAnswers.delegatesTo(adminRepository));
        Mockito.doReturn(Optional.empty()).when(racing).findByLoginId(LOGIN_ID);
        AdminBootstrap bootstrap = new AdminBootstrap(racing, passwordEncoder,
                new AdminProperties(LOGIN_ID, "admin-pass1"));

        AdminBootstrap.Result result = bootstrap.bootstrap();

        assertThat(result).isEqualTo(AdminBootstrap.Result.UNCHANGED);
        assertThat(adminRepository.count()).isEqualTo(1);
    }
}
