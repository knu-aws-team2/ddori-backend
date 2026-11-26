package com.knuawsteam2.backend.global.retrieval;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

/** 서버가 뜬 뒤 백그라운드에서 원문을 색인한다. 기동과 health를 막지 않는다. */
public class RetrievalWarmUp {

    private final InMemoryKnowledgeBaseRetriever retriever;

    public RetrievalWarmUp(InMemoryKnowledgeBaseRetriever retriever) {
        this.retriever = retriever;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        Thread.ofVirtual().name("retrieval-warmup").start(retriever::warmUp);
    }
}
