package com.knuawsteam2.backend.global.retrieval;

import java.util.List;

public interface KnowledgeBaseRetriever {

    List<RetrievedChunk> retrieve(String query);
}
