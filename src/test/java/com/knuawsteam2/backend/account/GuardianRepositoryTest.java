package com.knuawsteam2.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.config.JpaAuditingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
class GuardianRepositoryTest {

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void 저장하면_id와_생성_수정_시각이_채워진다() {
        Guardian saved = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));

        entityManager.flush();
        entityManager.clear();

        Guardian found = guardianRepository.findById(saved.getId()).orElseThrow();
        assertThat(found.getId()).isNotNull();
        assertThat(found.getLoginId()).isEqualTo("parent01");
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
    }

    @Test
    void 아이디로_존재_여부를_확인한다() {
        guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));

        assertThat(guardianRepository.existsByLoginId("parent01")).isTrue();
        assertThat(guardianRepository.existsByLoginId("nobody")).isFalse();
    }

    @Test
    void 같은_아이디로_저장하면_예외가_발생한다() {
        guardianRepository.saveAndFlush(new Guardian("parent01", "encoded-password", "김보호"));

        assertThatThrownBy(() -> guardianRepository.saveAndFlush(new Guardian("parent01", "other-password", "이보호")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
