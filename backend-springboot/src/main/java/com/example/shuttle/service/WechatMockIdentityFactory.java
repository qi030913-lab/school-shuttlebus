package com.example.shuttle.service;

import com.example.shuttle.model.WxCode2SessionResult;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Component
public class WechatMockIdentityFactory {
    public WxCode2SessionResult buildMockResult(String identityHint) {
        WxCode2SessionResult result = new WxCode2SessionResult();
        result.setOpenId("mock_" + sha256(identityHint).substring(0, 24));
        result.setSessionKey("mock_session_" + sha256("session_" + identityHint).substring(0, 24));
        result.setMockMode(true);
        return result;
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }
}
