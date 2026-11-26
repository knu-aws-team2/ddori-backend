package com.knuawsteam2.backend.training;

import static org.assertj.core.api.Assertions.assertThat;

import com.knuawsteam2.backend.global.retrieval.ActionGuideCatalog;
import com.knuawsteam2.backend.global.retrieval.ActionGuideLoader;
import com.knuawsteam2.backend.global.retrieval.ActionGuideSection;
import com.knuawsteam2.backend.global.retrieval.FakeKnowledgeBaseRetriever;
import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;
import org.junit.jupiter.api.Test;

class QuestionSourceVerifierTest {

    private static final String EQ_1 = "## 지진 발생 시\n흔들리는 동안은 탁자 아래로 들어가 몸을 보호하고, 탁자 다리를 꼭 잡습니다.";
    private static final String EQ_2 = "## 흔들림이 멈추면\n전기와 가스를 차단하고, 문을 열어 출구를 확보합니다.";
    private static final String FIRE = "## 불이 나면\n불을 발견하면 \"불이야!\"하고 큰 소리로 외쳐 주변에 알립니다.";

    private final QuestionSourceVerifier verifier = new QuestionSourceVerifier(new ActionGuideCatalog(List.of(
            new ActionGuideSection("earthquake.md", "지진 국민행동요령", "https://eq", "지진 발생 시", EQ_1),
            new ActionGuideSection("earthquake.md", "지진 국민행동요령", "https://eq", "흔들림이 멈추면", EQ_2),
            new ActionGuideSection("fire.md", "화재 국민행동요령", "https://fire", "불이 나면", FIRE))));

    @Test
    void 원문에_있는_인용은_통과한다() {
        assertThat(verifier.verify(QuestionType.OX, "earthquake.md", "탁자 아래로 들어가 몸을 보호하고")).isEmpty();
    }

    @Test
    void 띄어쓰기가_달라도_통과한다() {
        assertThat(verifier.verify(QuestionType.OX, "earthquake.md", "탁자아래로 들어가  몸을보호하고")).isEmpty();
    }

    @Test
    void 두_조각에_걸친_인용도_통과한다() {
        assertThat(verifier.verify(QuestionType.OX, "earthquake.md", "탁자 다리를 꼭 잡습니다. ## 흔들림이 멈추면")).isEmpty();
    }

    @Test
    void 원문에_없는_인용은_거절한다() {
        assertThat(verifier.verify(QuestionType.OX, "earthquake.md", "엘리베이터를 타고 빨리 내려갑니다"))
                .contains(RejectionReason.SOURCE_QUOTE_NOT_FOUND);
    }

    @Test
    void 다른_파일의_인용은_거절한다() {
        assertThat(verifier.verify(QuestionType.OX, "earthquake.md", "큰 소리로 외쳐 주변에 알립니다"))
                .contains(RejectionReason.SOURCE_QUOTE_NOT_FOUND);
    }

    @Test
    void 없는_파일이면_출처_불명이다() {
        assertThat(verifier.verify(QuestionType.OX, "tsunami.md", "탁자 아래로 들어가 몸을 보호하고"))
                .contains(RejectionReason.SOURCE_UNKNOWN);
        assertThat(verifier.verify(QuestionType.OX, null, "탁자 아래로 들어가 몸을 보호하고"))
                .contains(RejectionReason.SOURCE_UNKNOWN);
    }

    @Test
    void 순서_맞추기는_모든_줄이_원문에_있어야_한다() {
        String allFound = "탁자 아래로 들어가 몸을 보호하고\n전기와 가스를 차단하고\n문을 열어 출구를 확보합니다";
        String oneMissing = "탁자 아래로 들어가 몸을 보호하고\n엘리베이터를 타고 빨리 내려갑니다";

        assertThat(verifier.verify(QuestionType.ORDERING, "earthquake.md", allFound)).isEmpty();
        assertThat(verifier.verify(QuestionType.ORDERING, "earthquake.md", oneMissing))
                .contains(RejectionReason.SOURCE_QUOTE_NOT_FOUND);
    }

    @Test
    void 인용_줄_수가_유형에_맞지_않으면_형식_오류다() {
        String twoLines = "탁자 아래로 들어가 몸을 보호하고\n전기와 가스를 차단하고";
        String fourLines = twoLines + "\n" + twoLines;

        assertThat(verifier.verify(QuestionType.OX, "earthquake.md", twoLines))
                .contains(RejectionReason.INVALID_FORMAT);
        assertThat(verifier.verify(QuestionType.ORDERING, "earthquake.md", fourLines))
                .contains(RejectionReason.INVALID_FORMAT);
        assertThat(verifier.verify(QuestionType.OX, "earthquake.md", null))
                .contains(RejectionReason.INVALID_FORMAT);
    }

    @Test
    void 너무_짧은_인용은_거절한다() {
        assertThat(verifier.verify(QuestionType.OX, "earthquake.md", "탁자 아래"))
                .contains(RejectionReason.SOURCE_QUOTE_TOO_SHORT);
    }

    @Test
    void 출처_정보가_섞인_인용은_거절한다() {
        QuestionSourceVerifier withMetadata = new QuestionSourceVerifier(new ActionGuideCatalog(List.of(
                new ActionGuideSection("earthquake.md", "지진", "https://eq", "출처", "소관부서: 지진방재관리과 044-205-5192"))));

        assertThat(withMetadata.verify(QuestionType.OX, "earthquake.md", "소관부서: 지진방재관리과"))
                .contains(RejectionReason.SOURCE_QUOTE_METADATA);
    }

    @Test
    void fake_검색기의_근거는_실제_원문에_있다() {
        // 로컬 fake 모드에서 만든 후보도 저장할 수 있어야 한다.
        // fake 근거는 원문의 떨어진 문장을 이어 붙인 것이라, AI가 인용하는 단위인 문장마다 확인한다.
        QuestionSourceVerifier real = new QuestionSourceVerifier(new ActionGuideCatalog(ActionGuideLoader.loadFromClasspath()));

        for (RetrievedChunk chunk : new FakeKnowledgeBaseRetriever().retrieve("아무 질문")) {
            String sourceId = chunk.sourceUri().substring(chunk.sourceUri().lastIndexOf('/') + 1);
            for (String sentence : chunk.text().split("(?<=[.)])\\s+")) {
                assertThat(real.verify(QuestionType.OX, sourceId, sentence)).as(sentence).isEmpty();
            }
        }
    }

    @Test
    void 끝에_붙은_줄바꿈은_무시한다() {
        assertThat(verifier.verify(QuestionType.OX, "earthquake.md", "탁자 아래로 들어가 몸을 보호하고\n")).isEmpty();
    }

    // 원문 글머리표처럼 여러 줄에 걸친 조각. 모델이 두 줄에 걸쳐 인용할 수 있다.
    private static final String BULLETS = "## 흔들릴 때\n- 탁자 아래로 들어가 몸을 보호합니다.\n- 흔들림이 멈추면 전기와 가스를 차단합니다.";
    private static final String BULLETS_URI = "classpath:action-guides/earthquake.md";

    private final QuestionSourceVerifier bulletVerifier = new QuestionSourceVerifier(new ActionGuideCatalog(List.of(
            new ActionGuideSection("earthquake.md", "지진 국민행동요령", "https://eq", "흔들릴 때", BULLETS))));

    @Test
    void 생성한_후보를_그대로_저장_검증에_넣으면_통과한다_여러_줄_인용() {
        GeneratedQuestion ox = new GeneratedQuestion(
                QuestionType.OX, "흔들리면 탁자 아래로 들어가요", List.of("O", "X"), List.of("O"), "몸을 보호해요",
                List.of("몸을 보호합니다.\n- 흔들림이 멈추면 전기와\n"));

        QuestionCandidate candidate = accepted(ox);

        assertThat(candidate.sourceQuote()).doesNotContain("\n");
        assertThat(bulletVerifier.verify(candidate.type(), candidate.sourceId(), candidate.sourceQuote())).isEmpty();
    }

    @Test
    void 생성한_후보를_그대로_저장_검증에_넣으면_통과한다_순서_맞추기() {
        GeneratedQuestion ordering = new GeneratedQuestion(
                QuestionType.ORDERING, "순서대로 놓아 보세요", List.of("탁자 아래로", "몸 보호", "가스 차단"),
                List.of("탁자 아래로", "몸 보호", "가스 차단"),
                "차례대로 해요",
                List.of("탁자 아래로 들어가 몸을\n보호합니다.", "흔들림이 멈추면 전기와 가스를 차단합니다."));

        QuestionCandidate candidate = accepted(ordering);

        assertThat(candidate.sourceQuote().lines()).hasSize(2);
        assertThat(bulletVerifier.verify(candidate.type(), candidate.sourceId(), candidate.sourceQuote())).isEmpty();
    }

    private static QuestionCandidate accepted(GeneratedQuestion question) {
        QuestionCheckResult result = new QuestionCandidateValidator()
                .check(question, List.of(new RetrievedChunk(BULLETS, BULLETS_URI, 0.9)));
        assertThat(result.isAccepted()).as(String.valueOf(result.reason())).isTrue();
        return result.candidate();
    }
}
