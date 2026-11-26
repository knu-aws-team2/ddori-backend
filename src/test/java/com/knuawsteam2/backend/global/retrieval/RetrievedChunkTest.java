package com.knuawsteam2.backend.global.retrieval;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RetrievedChunkTest {

    @Test
    void 세_인자_생성자는_출처_제목과_주소를_null로_둔다() {
        RetrievedChunk chunk = new RetrievedChunk("본문", "s3://b/k", 0.5);

        assertThat(chunk.text()).isEqualTo("본문");
        assertThat(chunk.sourceUri()).isEqualTo("s3://b/k");
        assertThat(chunk.score()).isEqualTo(0.5);
        assertThat(chunk.sourceTitle()).isNull();
        assertThat(chunk.sourceUrl()).isNull();
    }
}
