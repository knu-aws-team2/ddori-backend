package com.knuawsteam2.backend.global.exception;

import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * 모든 에러를 ProblemDetail + code 형식으로 응답한다.
 * Spring MVC가 내는 오류(405, 415 등)는 부모 클래스가 ProblemDetail로 만들고, code에는 HTTP 상태 이름을 넣는다.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ProblemDetail handleBusinessException(BusinessException e) {
        ProblemDetail problemDetail = createProblemDetail(e.getErrorCode());
        e.getProperties().forEach(problemDetail::setProperty);
        return problemDetail;
    }

    // 로그인하지 않고 보호된 주소를 부르면 SecurityConfig의 진입점이 이 처리기로 넘긴다.
    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthenticationException(AuthenticationException e) {
        return createProblemDetail(ErrorCode.UNAUTHORIZED);
    }

    // 로그인은 했지만 역할이 맞지 않으면 SecurityConfig의 AccessDeniedHandler가 이 처리기로 넘긴다.
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDeniedException(AccessDeniedException e) {
        return createProblemDetail(ErrorCode.FORBIDDEN);
    }

    // 처리하지 못한 예외는 서버 로그에만 남기고, 응답에는 내부 메시지를 넣지 않는다.
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpectedException(Exception e) {
        log.error("처리하지 못한 예외", e);
        return createProblemDetail(ErrorCode.INTERNAL_ERROR);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldErrorResponse> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldErrorResponse(error.getField(), error.getDefaultMessage()))
                .toList();

        ProblemDetail problemDetail = createProblemDetail(ErrorCode.INVALID_INPUT);
        problemDetail.setProperty("errors", errors);
        return handleExceptionInternal(ex, problemDetail, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(ex, createProblemDetail(ErrorCode.INVALID_REQUEST_BODY), headers, status, request);
    }

    // 부모 클래스가 만든 ProblemDetail에 code가 없으면 HTTP 상태 이름(예: METHOD_NOT_ALLOWED)을 넣는다.
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail problemDetail && !hasCode(problemDetail)) {
            HttpStatus status = HttpStatus.resolve(statusCode.value());
            problemDetail.setProperty("code", status != null ? status.name() : "HTTP_" + statusCode.value());
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    private boolean hasCode(ProblemDetail problemDetail) {
        return problemDetail.getProperties() != null && problemDetail.getProperties().containsKey("code");
    }

    private ProblemDetail createProblemDetail(ErrorCode errorCode) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(errorCode.getStatus(), errorCode.getMessage());
        problemDetail.setProperty("code", errorCode.name());
        return problemDetail;
    }

    record FieldErrorResponse(String field, String message) {
    }
}
