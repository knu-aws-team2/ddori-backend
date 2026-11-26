package com.knuawsteam2.backend.global.retrieval;

import java.util.List;

/** AWS 없이 로컬과 테스트에서 쓰는 검색기. 질의와 상관없이 고정된 근거 조각을 돌려준다. */
public class FakeKnowledgeBaseRetriever implements KnowledgeBaseRetriever {

    public static final String FAKE_SOURCE_PREFIX = "fake://";

    private static final List<RetrievedChunk> CHUNKS = List.of(
            new RetrievedChunk(
                    "지진으로 흔들리는 동안은 탁자 아래로 들어가 몸을 보호하고, 탁자 다리를 꼭 잡습니다. "
                            + "흔들림이 멈추면 전기와 가스를 차단하고,문을 열어 출구를 확보합니다.",
                    FAKE_SOURCE_PREFIX + "earthquake.md",
                    0.9),
            new RetrievedChunk(
                    "건물 밖으로 나갈 때에는 계단을 이용하여 신속하게 이동합니다. (엘리베이터 사용 금지) "
                            + "떨어지는 물건에 유의하며 신속하게 운동장이나 공원 등 넓은 공간으로 대피합니다.(차량 이용 금지)",
                    FAKE_SOURCE_PREFIX + "earthquake.md",
                    0.6));

    @Override
    public List<RetrievedChunk> retrieve(String query) {
        return CHUNKS;
    }
}
