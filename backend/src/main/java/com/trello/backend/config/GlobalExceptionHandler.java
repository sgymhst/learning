package com.trello.backend.config;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Bean Validation で弾かれたリクエストを、フィールド単位のエラーとして返す。
     * Spring の既定メッセージは検証コードやメソッドシグネチャを含み、クライアントが読めないため整形する。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException e) {
        // Map.of は null 値を受け付けず NPE になるため、LinkedHashMap で組む
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fe : e.getBindingResult().getFieldErrors()) {
            String message = fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "不正な値です";
            fieldErrors.putIfAbsent(fe.getField(), message);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "入力内容に誤りがあります");
        body.put("errors", fieldErrors);
        return ResponseEntity.badRequest().body(body);
    }

    // TODO(#47): 全例外を 400 にまとめている下記は、ドメイン例外 → 404 / 想定外 → 500 に分離する。
    //            例外クラス名の漏洩もそこで止める。
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleAll(Exception e) {
        return ResponseEntity.badRequest().body(Map.of(
                "exceptionClass", e.getClass().getName(),
                "message", e.getMessage() != null ? e.getMessage() : "null",
                "cause", e.getCause() != null && e.getCause().getMessage() != null
                        ? e.getCause().getMessage() : "null"
        ));
    }
}
