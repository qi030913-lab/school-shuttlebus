package com.example.shuttle.service;

import com.example.shuttle.model.WxCode2SessionResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WechatMockIdentityFactoryTest {
    private WechatMockIdentityFactory wechatMockIdentityFactory;

    @BeforeEach
    void setUp() {
        wechatMockIdentityFactory = new WechatMockIdentityFactory();
    }

    @Test
    void buildMockResultReturnsStableIdentityForSameCode() {
        WxCode2SessionResult first = wechatMockIdentityFactory.buildMockResult("code-1");
        WxCode2SessionResult second = wechatMockIdentityFactory.buildMockResult("code-1");
        WxCode2SessionResult third = wechatMockIdentityFactory.buildMockResult("code-2");

        assertTrue(first.isMockMode());
        assertEquals(first.getOpenId(), second.getOpenId());
        assertEquals(first.getSessionKey(), second.getSessionKey());
        assertNotEquals(first.getOpenId(), third.getOpenId());
    }
}
