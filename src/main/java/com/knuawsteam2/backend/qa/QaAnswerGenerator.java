package com.knuawsteam2.backend.qa;

import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;

/** 질문과 근거 조각으로 답 초안을 만든다. 인용 검증은 호출하는 쪽이 한다. */
public interface QaAnswerGenerator {

    QaDraft generate(String question, List<RetrievedChunk> chunks);

    String name();
}
