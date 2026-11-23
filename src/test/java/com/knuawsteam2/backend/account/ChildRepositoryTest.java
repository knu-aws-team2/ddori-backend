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
class ChildRepositoryTest {

    @Autowired
    ChildRepository childRepository;

    @Autowired
    GuardianRepository guardianRepository;

    @Autowired
    TestEntityManager entityManager;

    @Test
    void 보호자와_연결된_아이를_저장하고_다시_조회한다() {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        Child saved = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));

        // 1차 캐시를 비워서 아래 조회가 실제로 DB에서 읽어 오게 한다.
        entityManager.flush();
        entityManager.clear();

        Child found = childRepository.findById(saved.getId()).orElseThrow();
        assertThat(found.getName()).isEqualTo("김아이");
        assertThat(found.getGuardian().getId()).isEqualTo(guardian.getId());
        assertThat(found.getLinkCode()).isNull();
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void 보호자_한_명에게_아이_여러_명을_연결할_수_있다() {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));

        childRepository.save(new Child(guardian, "김첫째", "대구광역시 북구"));
        childRepository.save(new Child(guardian, "김둘째", "대구광역시 북구"));
        entityManager.flush();

        assertThat(childRepository.count()).isEqualTo(2);
    }

    @Test
    void 없는_보호자에_연결하면_외래_키_제약으로_실패한다() {
        Guardian saved = guardianRepository.saveAndFlush(new Guardian("parent01", "encoded-password", "김보호"));
        // DB에 없는 id를 가리키는 보호자 참조를 만든다.
        Guardian missing = entityManager.getEntityManager().getReference(Guardian.class, saved.getId() + 999);

        assertThatThrownBy(() -> childRepository.saveAndFlush(new Child(missing, "김아이", "대구광역시 북구")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 지역을_저장하고_다시_읽는다() {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        Child saved = childRepository.save(new Child(guardian, "김아이", "대구광역시 북구"));
        entityManager.flush();
        entityManager.clear();

        Child found = childRepository.findById(saved.getId()).orElseThrow();
        assertThat(found.getRegionName()).isEqualTo("대구광역시 북구");
    }
}
