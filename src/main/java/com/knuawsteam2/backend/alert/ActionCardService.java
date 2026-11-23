package com.knuawsteam2.backend.alert;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 재난 종류(DST_SE_NM)로 행동 카드를 고른다. 재난문자 내용을 보지 않는 규칙 기반이다.
 * 재난 종류 → 카드 묶음 → 카드 순서로 찾는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ActionCardService {

    private final ActionCardGroupDisasterTypeRepository disasterTypeRepository;
    private final ActionCardRepository actionCardRepository;

    /** 재난 종류에 맞는 카드를 step 순서로 돌려준다. 대응표에 없는 재난 종류(예: 기타)나 null이면 빈 목록이다. */
    public List<ActionCardResponse> getCards(String disasterType) {
        if (disasterType == null) {
            return List.of();
        }
        // 앞뒤 공백은 기본 문장(FallbackSentences)과 같은 방식으로 무시한다.
        return disasterTypeRepository.findById(disasterType.trim())
                .map(mapping -> actionCardRepository.findAllByCardGroupIdOrderByStepAsc(mapping.getCardGroup().getId()))
                .orElse(List.of())
                .stream()
                .map(ActionCardResponse::from)
                .toList();
    }
}
