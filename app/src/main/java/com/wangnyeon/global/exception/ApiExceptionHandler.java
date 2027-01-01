package com.wangnyeon.global.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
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

    @ExceptionHandler({
        MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class,
        HandlerMethodValidationException.class,
        BindException.class
    })
    public ResponseEntity<ProblemDetail> handleBadRequest(Exception e) {
        log.warn("[INVALID_INPUT] {}", e.getMessage());
        return problem(ErrorCode.INVALID_INPUT);
    }

    private static ResponseEntity<ProblemDetail> problem(ErrorCode code) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(code.status(), code.message());
        body.setProperty("code", code.name());
        return ResponseEntity.status(code.status()).body(body);
    }
}
