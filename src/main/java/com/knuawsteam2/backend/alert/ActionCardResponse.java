package com.knuawsteam2.backend.alert;

/**
 * 아이에게 보여 주는 행동 카드 한 장. step 순서대로 한 장씩 보여 준다.
 * 근거 원문과 출처 URL은 검수용이라 담지 않는다.
 */
public record ActionCardResponse(int step, String text) {

    static ActionCardResponse from(ActionCard card) {
        return new ActionCardResponse(card.getStep(), card.getSentence());
    }
}
