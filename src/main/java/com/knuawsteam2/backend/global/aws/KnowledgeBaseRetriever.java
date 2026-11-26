package com.knuawsteam2.backend.global.aws;

import java.util.List;

public interface KnowledgeBaseRetriever {

    List<RetrievedChunk> retrieve(String query);
}
