package com.knuawsteam2.backend.global.ai;

/**
 * 기능이 만드는 임베딩(predict) 요청. model과 text만 필수이고 title, outputDimensionality는 null이면 본문에서 빼고,
 * location이 null이면 공통 설정 값을 쓴다.
 */
public record VertexEmbedRequest(
        String model,
        String text,
        String taskType,
        String title,
        Integer outputDimensionality,
        String location) {

    public VertexEmbedRequest {
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("model은 비어 있을 수 없다.");
        }
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("text는 비어 있을 수 없다.");
        }
    }
}
