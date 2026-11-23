package com.knuawsteam2.backend.alert;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** 위치는 "도와줘요"에만 붙인다. "괜찮아요"에 붙으면 400(LOCATION_NOT_ALLOWED)이다. */
public record AlertReplyRequest(@NotNull ReplyStatus status, @Valid ReplyLocation location) {
}
