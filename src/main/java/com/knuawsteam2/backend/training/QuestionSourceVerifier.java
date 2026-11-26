package com.knuawsteam2.backend.training;

import static com.knuawsteam2.backend.training.QuestionCandidateValidator.normalizeForMatch;

import com.knuawsteam2.backend.global.retrieval.ActionGuideCatalog;
import com.knuawsteam2.backend.global.retrieval.ActionGuideSection;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 저장할 문제의 근거(sourceId, sourceQuote)가 행동요령 원문 파일에 정말 있는지 확인한다.
 * 저장할 때는 생성 때의 검색 결과가 없으므로, 다시 검색하지 않고 원문 파일과 직접 대조한다. 그래서 결과가 늘 같다.
 * 대조 규칙은 생성 때와 같은 {@link QuestionCandidateValidator#normalizeForMatch}다.
 */
@Component
public class QuestionSourceVerifier {

    /** 파일 이름(예: earthquake.md) -> 그 파일의 원문 조각을 순서대로 이어 붙여 정규화한 글자. */
    private final Map<String, String> normalizedGuides;

    public QuestionSourceVerifier(ActionGuideCatalog catalog) {
        // 조각마다 따로 보지 않고 파일 하나로 잇는다. 인용이 두 조각에 걸쳐 있어도 찾을 수 있다.
        this.normalizedGuides = catalog.sections().stream()
                .collect(Collectors.groupingBy(
                        ActionGuideSection::fileName,
                        Collectors.mapping(s -> normalizeForMatch(s.text()), Collectors.joining())));
    }

    /** 문제가 없으면 빈 값, 있으면 거절 이유를 돌려준다. 순서 맞추기 인용은 줄바꿈으로 이은 1~3줄이다. */
    public Optional<RejectionReason> verify(QuestionType type, String sourceId, String sourceQuote) {
        String guide = sourceId == null ? null : normalizedGuides.get(sourceId);
        if (guide == null) {
            return Optional.of(RejectionReason.SOURCE_UNKNOWN);
        }
        List<String> quotes = sourceQuote == null ? null : Arrays.asList(sourceQuote.split("\n", -1));
        if (!QuestionCandidateValidator.validQuoteCount(type, quotes)) {
            return Optional.of(RejectionReason.INVALID_FORMAT);
        }
        for (String quote : quotes) {
            String normalized = normalizeForMatch(quote);
            if (QuestionCandidateValidator.containsMetadata(normalized)) {
                return Optional.of(RejectionReason.SOURCE_QUOTE_METADATA);
            }
            if (normalized.codePointCount(0, normalized.length()) < QuestionCandidateValidator.MIN_QUOTE_LENGTH) {
                return Optional.of(RejectionReason.SOURCE_QUOTE_TOO_SHORT);
            }
            if (!guide.contains(normalized)) {
                return Optional.of(RejectionReason.SOURCE_QUOTE_NOT_FOUND);
            }
        }
        return Optional.empty();
    }
}
