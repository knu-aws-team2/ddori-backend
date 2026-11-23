package com.knuawsteam2.backend.account;

import com.knuawsteam2.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 보호자가 만든 아이 계정. 보호자 한 명이 아이 여러 명을 둘 수 있다. (보호자 1 : 아이 N)
 * 아이는 아이디·비밀번호 없이, 보호자가 받은 연결 코드로 로그인한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Child extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 아이 쪽이 "N"이므로 외래 키(guardian_id)는 child 테이블에 있다.
    // LAZY: 아이를 조회할 때 보호자는 실제로 필요해질 때까지 불러오지 않는다.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "guardian_id")
    private Guardian guardian;

    private String name;

    // 알림을 받을 지역(regions.json 의 값). 지역이 없던 시절에 만든 아이는 null.
    private String regionName;

    // 아이 로그인용 6자리 코드. 한 번 쓰거나 만료되면 버리므로 비어 있을 수 있다.
    private String linkCode;

    private Instant linkCodeExpiresAt;

    public Child(Guardian guardian, String name, String regionName) {
        this.guardian = guardian;
        this.name = name;
        this.regionName = regionName;
    }

    /**
     * 새 연결 코드를 붙인다. 이전 코드가 있었다면 덮어써서 더는 쓸 수 없게 된다.
     */
    public void issueLinkCode(String linkCode, Instant expiresAt) {
        this.linkCode = linkCode;
        this.linkCodeExpiresAt = expiresAt;
    }

    /**
     * 코드가 있고 아직 만료되지 않았으면 true.
     */
    public boolean canLoginWithLinkCode(Instant now) {
        return linkCode != null && now.isBefore(linkCodeExpiresAt);
    }

    /**
     * 로그인에 쓴 코드를 지운다. 같은 코드로 다시 로그인할 수 없게 된다.
     */
    public void consumeLinkCode() {
        this.linkCode = null;
        this.linkCodeExpiresAt = null;
    }
}
