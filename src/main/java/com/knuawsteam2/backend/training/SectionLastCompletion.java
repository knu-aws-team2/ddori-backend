package com.knuawsteam2.backend.training;

import java.time.Instant;

/** 아이가 한 섹션에서 레슨을 마지막으로 끝낸 시각. 새 레슨(isNew) 판단에 쓴다. */
public record SectionLastCompletion(Long sectionId, Instant lastCompletedAt) {
}
