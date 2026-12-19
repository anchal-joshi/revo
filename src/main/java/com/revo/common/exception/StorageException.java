package com.revo.common.exception;

import org.springframework.http.HttpStatus;

public class StorageException extends ApiException {
    public StorageException(String message) {
        super(HttpStatus.BAD_GATEWAY, message);
    }
}