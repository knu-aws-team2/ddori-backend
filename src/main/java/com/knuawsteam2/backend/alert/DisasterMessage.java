package com.knuawsteam2.backend.alert;

import java.time.Instant;

/**
 * 재난 알림을 만들 때 쓰는 재난문자 한 건.
 * 모의 재난문자 API든 SQS(#13)든 들어온 데이터를 이 형태로 바꿔서 {@link DisasterAlertService}에 넘긴다.
 *
 * <p>재난안전데이터공유플랫폼 긴급재난문자 API(DSSP-IF-00247) 응답 필드와의 대응:
 *
 * <ul>
 *   <li>serialNumber: SN (일련번호)
 *   <li>message: MSG_CN (메시지 내용)
 *   <li>regionName: RCPTN_RGN_NM (수신 지역명)
 *   <li>emergencyStep: EMRG_STEP_NM (긴급단계명. 예: 위급재난, 긴급재난, 안전안내)
 *   <li>disasterType: DST_SE_NM (재해구분명. 예: 지진, 호우, 화재)
 *   <li>issuedAt: CRT_DT (생성일시)
 * </ul>
 */
public record DisasterMessage(
        String serialNumber,
        String message,
        String regionName,
        String emergencyStep,
        String disasterType,
        Instant issuedAt) {
}
