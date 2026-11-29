package com.trello.backend.config;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleAll(Exception e) {
        return ResponseEntity.badRequest().body(Map.of(
                "exceptionClass", e.getClass().getName(),
                "message", e.getMessage() != null ? e.getMessage() : "null",
                "cause", e.getCause() != null ? e.getCause().getMessage() : "null"
        ));
    }
}
