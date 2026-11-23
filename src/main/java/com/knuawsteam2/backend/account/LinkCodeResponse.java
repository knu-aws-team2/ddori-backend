package com.knuawsteam2.backend.account;

import java.time.Instant;

public record LinkCodeResponse(String linkCode, Instant linkCodeExpiresAt) {

    public static LinkCodeResponse from(Child child) {
        return new LinkCodeResponse(child.getLinkCode(), child.getLinkCodeExpiresAt());
    }
}
