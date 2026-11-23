package com.knuawsteam2.backend.alert;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Duration;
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
 * 외부 생성형 모델 API 로 재난문자를 쉬운 말로 바꾸는 변환기.
 * 일시적인 오류(5xx, 429, 연결 문제)는 한 번 더 시도하고, 그 밖의 실패는 바로 예외로 알린다.
 */
public class GeminiEasyMessageConverter implements EasyMessageConverter {

    private static final Logger log = LoggerFactory.getLogger(GeminiEasyMessageConverter.class);

    private static final int MAX_ATTEMPTS = 2;

    private final RestClient restClient;
    private final GeminiProperties properties;
    private final JsonMapper jsonMapper;

    public GeminiEasyMessageConverter(RestClient.Builder builder, GeminiProperties properties, JsonMapper jsonMapper) {
        this.restClient = builder.baseUrl(properties.baseUrl()).build();
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        if (isKeyBlank()) {
            log.warn("쉬운 말 변환 API 키가 비어 있어 변환 요청은 모두 실패로 처리된다.");
        }
    }

    @Override
    public EasyMessage convert(DisasterMessage message) {
        if (isKeyBlank()) {
            throw new EasyMessageConversionException("쉬운 말 변환 API 키가 설정되지 않았다.");
        }
        String requestBody = buildRequestBody(message);
        String responseBody = send(requestBody);
        return parse(responseBody);
    }

    @Override
    public String name() {
        return "gemini/" + properties.model();
    }

    private boolean isKeyBlank() {
        return properties.apiKey() == null || properties.apiKey().isBlank();
    }

    private String send(String requestBody) {
        for (int attempt = 1; ; attempt++) {
            try {
                String response = restClient.post()
                        .uri("/v1beta/models/{model}:generateContent", properties.model())
                        .header("x-goog-api-key", properties.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(String.class);
                if (response == null) {
                    throw new EasyMessageConversionException("쉬운 말 변환 응답이 비어 있다.");
                }
                return response;
            } catch (HttpServerErrorException | HttpClientErrorException.TooManyRequests
                     | ResourceAccessException e) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw new EasyMessageConversionException("쉬운 말 변환 호출에 실패했다. " + describe(e), e);
                }
                log.warn("쉬운 말 변환 호출을 다시 시도한다. attempt={}, {}", attempt, describe(e));
                pause();
            } catch (EasyMessageConversionException e) {
                throw e;
            } catch (RuntimeException e) {
                throw new EasyMessageConversionException("쉬운 말 변환 호출에 실패했다. " + describe(e), e);
            }
        }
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
            throw new EasyMessageConversionException("쉬운 말 변환 재시도 대기 중 중단되었다.", ie);
        }
    }

    private static String describe(RuntimeException e) {
        if (e instanceof RestClientResponseException responseException) {
            return "status=" + responseException.getStatusCode().value();
        }
        return "cause=" + e.getClass().getSimpleName();
    }

    private String buildRequestBody(DisasterMessage message) {
        Map<String, Object> termSchema = Map.of(
                "type", "OBJECT",
                "properties", Map.of(
                        "word", Map.of("type", "STRING"),
                        "meaning", Map.of("type", "STRING")),
                "required", List.of("word", "meaning"));
        Map<String, Object> responseSchema = Map.of(
                "type", "OBJECT",
                "properties", Map.of(
                        "sentence", Map.of("type", "STRING"),
                        "terms", Map.of("type", "ARRAY", "items", termSchema)),
                "required", List.of("sentence", "terms"));
        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", EasyMessagePrompt.systemInstruction()))),
                "contents", List.of(Map.of("parts", List.of(Map.of("text", EasyMessagePrompt.userText(message))))),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "responseSchema", responseSchema,
                        "temperature", 0.2,
                        "maxOutputTokens", 1024));
        return jsonMapper.writeValueAsString(body);
    }

    private EasyMessage parse(String responseBody) {
        GeminiResponse response;
        try {
            response = jsonMapper.readValue(responseBody, GeminiResponse.class);
        } catch (RuntimeException e) {
            throw new EasyMessageConversionException("쉬운 말 변환 응답을 읽지 못했다.", e);
        }
        if (response.promptFeedback() != null && response.promptFeedback().blockReason() != null) {
            throw new EasyMessageConversionException(
                    "쉬운 말 변환 요청이 차단되었다. reason=" + response.promptFeedback().blockReason());
        }
        if (response.candidates() == null || response.candidates().isEmpty()) {
            throw new EasyMessageConversionException("쉬운 말 변환 응답에 후보가 없다.");
        }
        Candidate candidate = response.candidates().get(0);
        if (!"STOP".equals(candidate.finishReason())) {
            throw new EasyMessageConversionException(
                    "쉬운 말 변환이 정상 종료되지 않았다. finishReason=" + candidate.finishReason());
        }
        String text = firstAnswerText(candidate);
        try {
            EasyMessage result = jsonMapper.readValue(text, EasyMessage.class);
            if (result == null) {
                throw new EasyMessageConversionException("쉬운 말 변환 결과가 비어 있다.");
            }
            return result;
        } catch (EasyMessageConversionException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new EasyMessageConversionException("쉬운 말 변환 결과가 JSON 형식이 아니다.", e);
        }
    }

    private static String firstAnswerText(Candidate candidate) {
        if (candidate.content() != null && candidate.content().parts() != null) {
            for (Part part : candidate.content().parts()) {
                if (!Boolean.TRUE.equals(part.thought()) && part.text() != null) {
                    return part.text();
                }
            }
        }
        throw new EasyMessageConversionException("쉬운 말 변환 응답에 본문이 없다.");
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GeminiResponse(List<Candidate> candidates, PromptFeedback promptFeedback) {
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
