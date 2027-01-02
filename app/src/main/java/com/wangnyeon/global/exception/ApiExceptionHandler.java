package com.wangnyeon.global.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(annotations = RestController.class)
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(WangNyeonException.class)
    public ResponseEntity<ProblemDetail> handleWangNyeon(WangNyeonException e) {
        ErrorCode code = e.getErrorCode();
        if (code.status().is5xxServerError()) {
            log.error("[{}] {}", code.name(), e.getMessage(), e);
        } else {
            log.warn("[{}] {}", code.name(), e.getMessage());
        }
        return problem(code);
    }

    // 요청 본문이 JSON이 아니거나 타입이 맞지 않으면 HttpMessageNotReadableException, @Valid 위반은 MethodArgumentNotValidException이다.
    @ExceptionHandler({
        MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class,
        HandlerMethodValidationException.class,
        MethodArgumentNotValidException.class,
        HttpMessageNotReadableException.class,
        BindException.class
    })
    public ResponseEntity<ProblemDetail> handleBadRequest(Exception e) {
        log.warn("[INVALID_INPUT] {}", e.getMessage());
        return problem(ErrorCode.INVALID_INPUT);
    }

    // 위에서 처리하지 않은 예외. Boot 기본 오류 응답은 ProblemDetail이 아니라서 형식을 맞춘다.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception e) {
        if (e instanceof ErrorResponse errorResponse) {
            // ResponseStatusException처럼 Spring이 상태를 정해 둔 예외는 그 상태를 그대로 쓴다.
            return ResponseEntity.status(errorResponse.getStatusCode())
                .headers(errorResponse.getHeaders())
                .body(errorResponse.getBody());
        }
        log.error("[INTERNAL_ERROR] {}", e.getMessage(), e);
        return problem(ErrorCode.INTERNAL_ERROR);
    }

    private static ResponseEntity<ProblemDetail> problem(ErrorCode code) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(code.status(), code.message());
        body.setProperty("code", code.name());
        return ResponseEntity.status(code.status()).body(body);
    }
}
