package com.knuawsteam2.backend.training;

import com.knuawsteam2.backend.global.retrieval.RetrievedChunk;
import java.util.List;

/** 검색한 근거로 훈련 문제 후보를 만든다. */
public interface QuestionGenerator {

    List<GeneratedQuestion> generate(String topic, QuestionCounts counts, List<RetrievedChunk> chunks);

    String name();
}
