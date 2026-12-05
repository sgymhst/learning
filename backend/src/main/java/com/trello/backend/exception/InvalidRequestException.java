package com.trello.backend.exception;

/**
 * 入力値の形式は正しいが、現在のデータ状態と矛盾していることを表す（例: 移動先の位置が範囲外）。
 * HTTP 400 にマップされる。
 *
 * IllegalArgumentException を継承するのは既存の呼び出し側・テストとの互換のため。
 * ハンドラは IllegalArgumentException 全般ではなくこの型だけを拾う（フレームワーク内部の
 * IllegalArgumentException を 400 に誤って分類しないため）。
 */
public class InvalidRequestException extends IllegalArgumentException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
