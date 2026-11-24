package com.example.shuttle.exception;

public class WechatPhoneAuthorizationException extends RuntimeException {
    public WechatPhoneAuthorizationException(String message) {
        super(message);
    }
}
