package com.example.shuttle.model;

public record WechatPhoneNumberResult(
        String phoneNumber,
        String purePhoneNumber,
        String countryCode,
        String watermarkAppId,
        long watermarkTimestamp
) {
}
