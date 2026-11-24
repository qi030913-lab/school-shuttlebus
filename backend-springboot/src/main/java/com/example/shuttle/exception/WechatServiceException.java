package com.example.shuttle.exception;

public class WechatServiceException extends IllegalStateException {
    public WechatServiceException(String message) {
        super(message);
    }

    public WechatServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
