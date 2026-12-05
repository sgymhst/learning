package com.trello.backend.exception;

/** 指定されたカード・リストが存在しないことを表す。HTTP 404 にマップされる。 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
