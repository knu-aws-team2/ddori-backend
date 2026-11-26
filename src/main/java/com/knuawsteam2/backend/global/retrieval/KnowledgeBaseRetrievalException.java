package com.knuawsteam2.backend.global.retrieval;

public class KnowledgeBaseRetrievalException extends RuntimeException {

    public KnowledgeBaseRetrievalException(String message, Throwable cause) {
        super(message, cause);
    }

    public KnowledgeBaseRetrievalException(String message) {
        super(message);
    }
}
