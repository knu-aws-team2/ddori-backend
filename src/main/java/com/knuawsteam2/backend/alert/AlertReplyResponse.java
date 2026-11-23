package com.knuawsteam2.backend.alert;

import java.time.Instant;

public record AlertReplyResponse(Long alertId, ReplyStatus status, ReplyLocation location, Instant respondedAt) {

    public static AlertReplyResponse from(AlertReply reply) {
        return new AlertReplyResponse(
                reply.getAlert().getId(), reply.getStatus(), reply.getLocation(), reply.getRespondedAt());
    }
}
