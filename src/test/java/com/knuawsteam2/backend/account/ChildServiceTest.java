package com.knuawsteam2.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import com.knuawsteam2.backend.TestcontainersConfiguration;
import com.knuawsteam2.backend.global.exception.BusinessException;
import com.knuawsteam2.backend.global.exception.ErrorCode;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class ChildServiceTest {

    @Autowired
    ChildService childService;

    @Autowired
    ChildRepository childRepository;

    @Autowired
    GuardianRepository guardianRepository;

    // 어떤 코드가 나올지 테스트가 정할 수 있게 가짜로 바꾼다.
    @MockitoBean
    LinkCodeGenerator linkCodeGenerator;

    @Test
    void 아이를_등록하면_연결_코드와_10분_뒤_만료_시각이_저장된다() {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        given(linkCodeGenerator.generate()).willReturn("123456");

        Instant before = Instant.now();
        ChildCreateResponse response = childService.createChild(guardian.getId(), new ChildCreateRequest("김아이", "대구광역시 북구"));
        Instant after = Instant.now();

        assertThat(response.linkCode()).isEqualTo("123456");
        assertThat(response.linkCodeExpiresAt())
                .isBetween(before.plus(ChildService.LINK_CODE_TTL), after.plus(ChildService.LINK_CODE_TTL));

        Child saved = childRepository.findById(response.id()).orElseThrow();
        assertThat(saved.getGuardian().getId()).isEqualTo(guardian.getId());
        assertThat(saved.getLinkCode()).isEqualTo("123456");
    }

    @Test
    void 이미_쓰이는_코드가_나오면_다시_뽑는다() {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        // 첫째가 111111을 받는다.
        given(linkCodeGenerator.generate()).willReturn("111111");
        childService.createChild(guardian.getId(), new ChildCreateRequest("김첫째", "대구광역시 북구"));

        // 둘째 때 처음에 같은 111111이 나오고, 다시 뽑아서 222222가 나온다.
        given(linkCodeGenerator.generate()).willReturn("111111", "222222");
        ChildCreateResponse second = childService.createChild(guardian.getId(), new ChildCreateRequest("김둘째", "대구광역시 북구"));

        assertThat(second.linkCode()).isEqualTo("222222");
    }

    @Test
    void 계속_겹치는_코드만_나오면_예외가_발생한다() {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        given(linkCodeGenerator.generate()).willReturn("111111");
        childService.createChild(guardian.getId(), new ChildCreateRequest("김첫째", "대구광역시 북구"));

        assertThatThrownBy(() -> childService.createChild(guardian.getId(), new ChildCreateRequest("김둘째", "대구광역시 북구")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 보호자가_없으면_UNAUTHORIZED_예외가_발생한다() {
        assertThatThrownBy(() -> childService.createChild(999_999L, new ChildCreateRequest("김아이", "대구광역시 북구")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void 코드를_재발급하면_새_코드로_바뀌고_만료_시각도_다시_10분이_된다() {
        Guardian guardian = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        given(linkCodeGenerator.generate()).willReturn("111111", "222222");
        ChildCreateResponse created = childService.createChild(guardian.getId(), new ChildCreateRequest("김아이", "대구광역시 북구"));

        Instant before = Instant.now();
        LinkCodeResponse reissued = childService.reissueLinkCode(guardian.getId(), created.id());

        assertThat(reissued.linkCode()).isEqualTo("222222");
        assertThat(reissued.linkCodeExpiresAt()).isAfterOrEqualTo(before.plus(ChildService.LINK_CODE_TTL));
        assertThat(childRepository.existsByLinkCode("111111")).isFalse();
    }

    @Test
    void 다른_보호자의_아이_코드는_재발급할_수_없다() {
        Guardian owner = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        Guardian other = guardianRepository.save(new Guardian("parent02", "encoded-password", "이보호"));
        given(linkCodeGenerator.generate()).willReturn("111111");
        ChildCreateResponse created = childService.createChild(owner.getId(), new ChildCreateRequest("김아이", "대구광역시 북구"));

        assertThatThrownBy(() -> childService.reissueLinkCode(other.getId(), created.id()))
                .isInstanceOf(ChildNotFoundException.class);
    }

    @Test
    void 아이_목록은_내_아이만_등록한_순서대로_돌려준다() {
        Guardian me = guardianRepository.save(new Guardian("parent01", "encoded-password", "김보호"));
        Guardian other = guardianRepository.save(new Guardian("parent02", "encoded-password", "이보호"));
        given(linkCodeGenerator.generate()).willReturn("111111", "222222", "333333");
        childService.createChild(me.getId(), new ChildCreateRequest("김첫째", "대구광역시 북구"));
        childService.createChild(other.getId(), new ChildCreateRequest("이아이", "대구광역시 북구"));
        childService.createChild(me.getId(), new ChildCreateRequest("김둘째", "대구광역시 북구"));

        assertThat(childService.getChildren(me.getId()))
                .extracting(ChildResponse::name)
                .containsExactly("김첫째", "김둘째");
    }
}
