package com.knuawsteam2.backend.alert;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.List;

/**
 * 단건 알림 응답. 목록과 같은 알림 필드를 최상위에 펼치고, 이 아이가 남긴 응답(myReply)과 행동 카드(actionCards)를 더한다.
 * 응답이 없으면 myReply 는 null 이다. 카드가 없는 재난 종류면 actionCards 는 빈 배열이다.
 */
public record ChildAlertDetailResponse(
        @JsonUnwrapped ChildAlertResponse alert,
        AlertReplyResponse myReply,
        List<ActionCardResponse> actionCards) {
}
