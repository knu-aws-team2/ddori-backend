package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 재난문자 한 건으로 만든 재난 알림.
 * 같은 재난문자로 알림이 두 번 생기지 않게 일련번호(serialNumber)에 UNIQUE 제약을 둔다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DisasterAlert extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String serialNumber;

    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(columnDefinition = "TEXT")
    private String regionName;

    private String emergencyStep;

    private String disasterType;

    private Instant issuedAt;

    public DisasterAlert(DisasterMessage message) {
        this.serialNumber = message.serialNumber();
        this.message = message.message();
        this.regionName = message.regionName();
        this.emergencyStep = message.emergencyStep();
        this.disasterType = message.disasterType();
        this.issuedAt = message.issuedAt();
    }
}
