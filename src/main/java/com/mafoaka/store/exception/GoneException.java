package com.mafoaka.store.exception;

import org.springframework.http.HttpStatus;

public class GoneException extends ApiException {
    public GoneException(String message) { super(HttpStatus.GONE, message); }
}
