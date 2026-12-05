package com.trello.backend.config;

import com.trello.backend.exception.InvalidRequestException;
import com.trello.backend.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 例外を HTTP ステータスに振り分ける。
 *
 * ResponseEntityExceptionHandler を継承することで、405（メソッド不許可）・415（Content-Type 不正）・
 * 400（JSON 不正・型不一致）といった Spring 標準の例外は本来のステータスのまま返る。
 * 以前は Exception.class で全例外を 400 にまとめており、これらを上書きしていた。
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 存在しないカード・リスト → 404 */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(ResourceNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body(e.getMessage()));
    }

    /** データ状態と矛盾する入力（移動先の位置が範囲外など） → 400 */
    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidRequest(InvalidRequestException e) {
        return ResponseEntity.badRequest().body(body(e.getMessage()));
    }

    /**
     * Bean Validation で弾かれたリクエストを、フィールド単位のエラーとして返す。
     * @ExceptionHandler ではなく親クラスのメソッドを上書きするのは、親が同じ例外のハンドラを
     * 既に持っており、二重に宣言すると起動時に曖昧なマッピングで失敗するため。
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // Map.of は null 値を受け付けず NPE になるため、LinkedHashMap で組む
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fe : e.getBindingResult().getFieldErrors()) {
            String message = fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "不正な値です";
            fieldErrors.putIfAbsent(fe.getField(), message);
        }

        Map<String, Object> body = body("入力内容に誤りがあります");
        body.put("errors", fieldErrors);
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * 想定外の例外 → 500。
     * 例外のクラス名・メッセージ・原因はレスポンスに出さず、ログにだけ残す（内部構造の漏洩防止）。
     * Spring 標準の例外（405 など）は親クラスのハンドラが先に処理するため、ここには来ない。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception e) {
        log.error("想定外の例外が発生しました", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(body("サーバー内部でエラーが発生しました"));
    }

    private static Map<String, Object> body(String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", message);
        return body;
    }
}
