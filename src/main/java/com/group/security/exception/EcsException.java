package com.group.security.exception;

public class EcsException extends RuntimeException{

    public EcsException(String message) {
        super(message);
    }

    public EcsException(Throwable cause) {
        super(cause);
    }

    public EcsException(String message, Throwable cause) {
        super(message, cause);
    }

    public EcsException(String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
        super(message, cause, enableSuppression, writableStackTrace);
    }
}
