package com.knuawsteam2.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.security.JwtIssuer;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class ChildAuthServiceTest {

    @Autowired
    ChildAuthService childAuthService;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    JwtDecoder jwtDecoder;

    @Autowired
    EntityManager entityManager;

    private Child saveChildWithCode(String code, Instant expiresAt) {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        Child child = new Child(guardian, "김아이", "대구광역시 북구");
        child.issueLinkCode(code, expiresAt);
        return childRepository.save(child);
    }

    @Test
    void 맞는_코드면_아이_토큰을_30일_유효기간으로_발급한다() {
        Child child = saveChildWithCode("123456", Instant.now().plusSeconds(600));

        LoginResponse response = childAuthService.login(new ChildLoginRequest("123456"));

        Jwt jwt = jwtDecoder.decode(response.accessToken());
        assertThat(jwt.getSubject()).isEqualTo(String.valueOf(child.getId()));
        assertThat(jwt.getClaimAsString(JwtIssuer.ROLE_CLAIM)).isEqualTo("CHILD");
        assertThat(response.expiresIn()).isEqualTo(Duration.ofDays(30).toSeconds());
    }

    @Test
    void 로그인하면_코드가_지워져서_같은_코드로_다시_로그인할_수_없다() {
        Child child = saveChildWithCode("123456", Instant.now().plusSeconds(600));
        childAuthService.login(new ChildLoginRequest("123456"));

        // 1차 캐시가 아니라 DB에서 다시 읽어서, 코드가 실제로 NULL로 바뀌었는지 확인한다.
        entityManager.flush();
        entityManager.clear();
        assertThat(childRepository.findById(child.getId()).orElseThrow().getLinkCode()).isNull();
        assertThatThrownBy(() -> childAuthService.login(new ChildLoginRequest("123456")))
                .isInstanceOf(InvalidLinkCodeException.class);
    }

    @Test
    void 만료된_코드면_예외가_발생한다() {
        saveChildWithCode("123456", Instant.now().minusSeconds(1));

        assertThatThrownBy(() -> childAuthService.login(new ChildLoginRequest("123456")))
                .isInstanceOf(InvalidLinkCodeException.class);
    }

    @Test
    void 없는_코드면_예외가_발생한다() {
        assertThatThrownBy(() -> childAuthService.login(new ChildLoginRequest("000000")))
                .isInstanceOf(InvalidLinkCodeException.class);
    }
}
