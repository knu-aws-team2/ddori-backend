package com.knuawsteam2.backend.alert;

import com.knuawsteam2.backend.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

    @Column(columnDefinition = "TEXT")
    private String easyMessage;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<Term> terms;

    @Enumerated(EnumType.STRING)
    private ConversionStatus conversionStatus;

    private String convertedBy;

    public DisasterAlert(DisasterMessage message) {
        this.serialNumber = message.serialNumber();
        this.message = message.message();
        this.regionName = message.regionName();
        this.emergencyStep = message.emergencyStep();
        this.disasterType = message.disasterType();
        this.issuedAt = message.issuedAt();
        this.conversionStatus = ConversionStatus.PENDING;
    }

    /** 변환 대기 중일 때만 결과를 저장하고 DONE 으로 바꾼다. 이미 끝난 알림은 건드리지 않는다. */
    public void completeConversion(EasyMessage easyMessage, String convertedBy) {
        if (easyMessage == null || easyMessage.terms() == null) {
            throw new IllegalArgumentException("변환 결과와 단어 풀이는 비어 있을 수 없다.");
        }
        if (conversionStatus != ConversionStatus.PENDING) {
            return;
        }
        this.easyMessage = easyMessage.sentence();
        this.terms = List.copyOf(easyMessage.terms());
        this.convertedBy = convertedBy;
        this.conversionStatus = ConversionStatus.DONE;
    }

    /** 변환 대기 중일 때만 FAILED 로 바꾼다. */
    public void failConversion() {
        if (conversionStatus == ConversionStatus.PENDING) {
            this.conversionStatus = ConversionStatus.FAILED;
        }
    }
}
