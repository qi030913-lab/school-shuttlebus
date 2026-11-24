package com.example.shuttle.exception;

public class WechatAccessTokenInvalidException extends RuntimeException {
    public WechatAccessTokenInvalidException() {
        super("微信接口调用凭据无效");
    }
}
