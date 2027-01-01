package com.wangnyeon.global.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(WangNyeonException.class)
    public ModelAndView handleWangNyeon(WangNyeonException e) {
        ErrorCode code = e.getErrorCode();
        if (code.status().is5xxServerError()) {
            log.error("[{}] {}", code.name(), e.getMessage(), e);
        } else {
            log.warn("[{}] {}", code.name(), e.getMessage());
        }
        return errorView(code);
    }

    // ?year=abc, 필수 파라미터 누락, @Min/@Max 위반 같은 잘못된 요청
    @ExceptionHandler({
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class,
            HandlerMethodValidationException.class,
            BindException.class
    })
    public ModelAndView handleBadRequest(Exception e) {
        log.warn("[INVALID_INPUT] {}", e.getMessage());
        return errorView(ErrorCode.INVALID_INPUT);
    }

    private ModelAndView errorView(ErrorCode code) {
        ModelAndView mav = new ModelAndView("error/business");
        mav.setStatus(code.status());
        mav.addObject("status", code.status().value());
        mav.addObject("message", code.message());
        return mav;
    }
}
