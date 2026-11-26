package com.knuawsteam2.backend.global.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Vertex AI generateContent 호출 공통 클라이언트. 모델 ID와 프롬프트는 쓰는 기능이 정한다.
 * 일시적인 오류(5xx, 429, 연결 문제)와 만료된 토큰(401)은 한 번 더 시도하고, 그 밖의 실패는 바로 예외로 알린다.
 */
public class VertexAiClient {

    private static final Logger log = LoggerFactory.getLogger(VertexAiClient.class);

    private static final int MAX_ATTEMPTS = 2;

    private final RestClient restClient;
    private final VertexAiProperties properties;
    private final VertexAccessTokenProvider tokenProvider;
    private final JsonMapper jsonMapper;

    public VertexAiClient(RestClient restClient, VertexAiProperties properties,
                          VertexAccessTokenProvider tokenProvider, JsonMapper jsonMapper) {
        this.restClient = restClient;
        this.properties = properties;
        this.tokenProvider = tokenProvider;
        this.jsonMapper = jsonMapper;
    }

    /** 모델이 돌려준 첫 본문 텍스트. */
    public String generateContent(VertexGenerateRequest request) {
        requireProjectId();
        String requestBody = jsonMapper.writeValueAsString(buildBody(request));
        return parse(send(request.model(), "generateContent", properties.location(), false, requestBody));
    }

    /** 텍스트 하나의 임베딩 벡터. 입력이 길면 Vertex가 잘라서 계산하고 truncated로 알린다. */
    public VertexEmbedding embed(VertexEmbedRequest request) {
        requireProjectId();
        String location = request.location() != null && !request.location().isBlank()
                ? request.location().trim() : properties.location();
        String requestBody = jsonMapper.writeValueAsString(buildEmbedBody(request));
        return parseEmbedding(send(request.model(), "predict", location, true, requestBody));
    }

    private void requireProjectId() {
        if (properties.projectId() == null || properties.projectId().isBlank()) {
            throw new VertexAiException("Vertex AI 프로젝트 ID(AI_VERTEX_PROJECT_ID)가 설정되지 않았다.");
        }
    }

    private String send(String model, String action, String location, boolean useRegionalHost, String requestBody) {
        // 임베딩만, 기본 호스트를 쓰면서 지역이 global이 아니면 그 지역 호스트로 보낸다. 절대 주소는 RestClient의 baseUrl을 무시한다.
        boolean regionalHost = useRegionalHost && !VertexAiProperties.DEFAULT_LOCATION.equals(location)
                && VertexAiProperties.DEFAULT_BASE_URL.equals(properties.baseUrl());
        String host = regionalHost ? "https://" + location + "-aiplatform.googleapis.com" : "";
        for (int attempt = 1; ; attempt++) {
            try {
                String response = restClient.post()
                        .uri(host + "/v1/projects/{project}/locations/{location}/publishers/google/models/{model}:{action}",
                                properties.projectId().trim(), location, model, action)
                        .headers(headers -> headers.setBearerAuth(tokenProvider.accessToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(String.class);
                if (response == null) {
                    throw new VertexAiException("Vertex AI 응답이 비어 있다.");
                }
                return response;
            } catch (HttpClientErrorException.Unauthorized e) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw failure(e);
                }
                log.warn("Vertex AI 호출을 다시 시도한다. attempt={}, {}", attempt, describe(e));
                tokenProvider.invalidate();
            } catch (HttpServerErrorException | HttpClientErrorException.TooManyRequests
                     | ResourceAccessException e) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw failure(e);
                }
                log.warn("Vertex AI 호출을 다시 시도한다. attempt={}, {}", attempt, describe(e));
                pause();
            } catch (VertexAiException e) {
                throw e;
            } catch (RuntimeException e) {
                throw failure(e);
            }
        }
    }

    private static VertexAiException failure(RuntimeException e) {
        Integer status = e instanceof RestClientResponseException r ? r.getStatusCode().value() : null;
        // 응답 예외의 메시지에는 Vertex 응답 본문이 들어 있어 cause로 달지 않는다. 연결 오류는 그대로 단다.
        Throwable cause = e instanceof RestClientResponseException ? null : e;
        return new VertexAiException("Vertex AI 호출에 실패했다. " + describe(e), cause, status);
    }

    private void pause() {
        Duration delay = properties.retryDelay();
        if (delay == null || delay.isZero() || delay.isNegative()) {
            return;
        }
        try {
            Thread.sleep(delay.toMillis());
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new VertexAiException("Vertex AI 재시도 대기 중 중단되었다.", ie);
        }
    }

    /** 응답 본문과 토큰은 로그와 메시지에 남기지 않는다. */
    private static String describe(RuntimeException e) {
        if (e instanceof RestClientResponseException responseException) {
            return "status=" + responseException.getStatusCode().value();
        }
        return "cause=" + e.getClass().getSimpleName();
    }

    private static Map<String, Object> buildBody(VertexGenerateRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (request.systemInstruction() != null) {
            body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", request.systemInstruction()))));
        }
        body.put("contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", request.userText())))));
        Map<String, Object> config = new LinkedHashMap<>();
        if (request.responseSchema() != null) {
            config.put("responseMimeType", "application/json");
            config.put("responseSchema", request.responseSchema());
        }
        if (request.temperature() != null) {
            config.put("temperature", request.temperature());
        }
        if (request.maxOutputTokens() != null) {
            config.put("maxOutputTokens", request.maxOutputTokens());
        }
        if (request.thinkingLevel() != null) {
            config.put("thinkingConfig", Map.of("thinkingLevel", request.thinkingLevel()));
        }
        if (!config.isEmpty()) {
            body.put("generationConfig", config);
        }
        return body;
    }

    private static Map<String, Object> buildEmbedBody(VertexEmbedRequest request) {
        Map<String, Object> instance = new LinkedHashMap<>();
        instance.put("content", request.text());
        if (request.taskType() != null) {
            instance.put("task_type", request.taskType());
        }
        if (request.title() != null) {
            instance.put("title", request.title());
        }
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("autoTruncate", true);
        if (request.outputDimensionality() != null) {
            parameters.put("outputDimensionality", request.outputDimensionality());
        }
        return Map.of("instances", List.of(instance), "parameters", parameters);
    }

    private VertexEmbedding parseEmbedding(String responseBody) {
        EmbedResponse response;
        try {
            response = jsonMapper.readValue(responseBody, EmbedResponse.class);
        } catch (RuntimeException e) {
            throw new VertexAiException("Vertex AI 응답을 읽지 못했다.", e);
        }
        if (response.predictions() == null || response.predictions().isEmpty()
                || response.predictions().get(0) == null) {
            throw new VertexAiException("Vertex AI 응답에 임베딩 예측이 없다.");
        }
        Embeddings embeddings = response.predictions().get(0).embeddings();
        if (embeddings == null || embeddings.values() == null || embeddings.values().isEmpty()) {
            throw new VertexAiException("Vertex AI 응답에 임베딩 값이 없다.");
        }
        float[] values = new float[embeddings.values().size()];
        for (int i = 0; i < values.length; i++) {
            Double value = embeddings.values().get(i);
            if (value == null) {
                throw new VertexAiException("Vertex AI 응답의 임베딩 값이 올바르지 않다.");
            }
            values[i] = value.floatValue();
        }
        boolean truncated = embeddings.statistics() != null && Boolean.TRUE.equals(embeddings.statistics().truncated());
        return new VertexEmbedding(values, truncated);
    }

    private String parse(String responseBody) {
        GenerateResponse response;
        try {
            response = jsonMapper.readValue(responseBody, GenerateResponse.class);
        } catch (RuntimeException e) {
            throw new VertexAiException("Vertex AI 응답을 읽지 못했다.", e);
        }
        if (response.promptFeedback() != null && response.promptFeedback().blockReason() != null) {
            throw new VertexAiException("Vertex AI 요청이 차단되었다. reason=" + response.promptFeedback().blockReason());
        }
        if (response.candidates() == null || response.candidates().isEmpty()) {
            throw new VertexAiException("Vertex AI 응답에 후보가 없다.");
        }
        Candidate candidate = response.candidates().get(0);
        if (!"STOP".equals(candidate.finishReason())) {
            throw new VertexAiException("Vertex AI가 정상 종료되지 않았다. finishReason=" + candidate.finishReason());
        }
        if (candidate.content() != null && candidate.content().parts() != null) {
            for (Part part : candidate.content().parts()) {
                if (!Boolean.TRUE.equals(part.thought()) && part.text() != null) {
                    return part.text();
                }
            }
        }
        throw new VertexAiException("Vertex AI 응답에 본문이 없다.");
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EmbedResponse(List<Prediction> predictions) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Prediction(Embeddings embeddings) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Embeddings(List<Double> values, EmbedStatistics statistics) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EmbedStatistics(Boolean truncated) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GenerateResponse(List<Candidate> candidates, PromptFeedback promptFeedback) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Candidate(Content content, String finishReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Content(List<Part> parts) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Part(String text, Boolean thought) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record PromptFeedback(String blockReason) {
    }
}
