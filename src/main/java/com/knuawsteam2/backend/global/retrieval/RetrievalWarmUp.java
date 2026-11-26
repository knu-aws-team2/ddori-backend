package com.knuawsteam2.backend.global.retrieval;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

/**
 * 서버가 뜬 뒤 백그라운드에서 원문을 색인한다. 기동과 health를 막지 않는다.
 * 실제로 고른 검색기가 메모리 검색기일 때만 시작하므로, 속성 값 표기와 상관없이 검색기 선택과 같이 움직인다.
 */
public class RetrievalWarmUp {

    private final KnowledgeBaseRetriever retriever;

    public RetrievalWarmUp(KnowledgeBaseRetriever retriever) {
        this.retriever = retriever;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (retriever instanceof InMemoryKnowledgeBaseRetriever inMemory) {
            Thread.ofVirtual().name("retrieval-warmup").start(inMemory::warmUp);
        }
    }
}
