-- 레슨 완료 포인트(points_earned), 오답 기록(training_wrong_answer), 훈련 배지(badge, child_badge) 추가.
-- 총 포인트는 완료 기록의 points_earned 합산으로 구하고, 레벨은 총 포인트에서 30P당 1레벨로 계산한다.

-- 이미 있는 완료 기록은 10P로 채운다. 그 뒤 기본값을 지워서, 포인트를 빠뜨린 INSERT는 조용히 10P가 되지 않고 거부되게 한다.
ALTER TABLE training_lesson_completion
    ADD COLUMN points_earned INTEGER NOT NULL DEFAULT 10,
    ADD CONSTRAINT ck_training_lesson_completion_points CHECK (points_earned >= 0);
ALTER TABLE training_lesson_completion ALTER COLUMN points_earned DROP DEFAULT;

-- 아이별 오답 기록(REVIEW-01 AI 맞춤 복습용). 같은 문제를 다시 틀리면 wrong_count를 올리고 시각을 갱신한다.
CREATE TABLE training_wrong_answer (
    id            BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    child_id      BIGINT      NOT NULL,
    question_id   BIGINT      NOT NULL,
    wrong_count   INTEGER     NOT NULL,
    last_wrong_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_training_wrong_answer_child FOREIGN KEY (child_id) REFERENCES child (id),
    CONSTRAINT fk_training_wrong_answer_question FOREIGN KEY (question_id) REFERENCES training_question (id),
    CONSTRAINT uk_training_wrong_answer_child_question UNIQUE (child_id, question_id),
    CONSTRAINT ck_training_wrong_answer_count CHECK (wrong_count >= 1)
);

CREATE INDEX idx_training_wrong_answer_question_id ON training_wrong_answer (question_id);

-- 배지 마스터. section_id가 NULL이면 공통 배지(예: 첫 훈련 완료), 값이 있으면 해당 재난 섹션 배지다.
-- PostgreSQL의 UNIQUE 제약은 NULL을 서로 다른 값으로 취급하므로 공통 배지는 여러 개 둘 수 있고 섹션 배지는 섹션당 1개로 제한된다.
CREATE TABLE badge (
    id                    BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code                  VARCHAR(40) NOT NULL,
    name                  VARCHAR(50) NOT NULL,
    section_id            BIGINT,
    required_lesson_count INTEGER     NOT NULL,
    CONSTRAINT fk_badge_section FOREIGN KEY (section_id) REFERENCES training_section (id),
    CONSTRAINT uk_badge_code UNIQUE (code),
    CONSTRAINT uk_badge_section UNIQUE (section_id),
    CONSTRAINT ck_badge_required_lesson_count CHECK (required_lesson_count >= 1)
);

INSERT INTO badge (code, name, section_id, required_lesson_count)
VALUES ('FIRST_TRAINING', '준비 새싹', NULL, 1);

INSERT INTO badge (code, name, section_id, required_lesson_count)
SELECT v.code, v.name, s.id, v.required_lesson_count
FROM (VALUES
    ('EARTHQUAKE_MASTER', '튼튼 거북이', 'EARTHQUAKE', 3),
    ('WATER_MASTER', '우산 지킴이', 'WATER', 3),
    ('FIRE_MASTER', '불조심 소방관', 'FIRE', 3),
    ('HEAT_MASTER', '더위 지킴이', 'HEAT', 3)
) AS v (code, name, section_code, required_lesson_count)
JOIN training_section s ON s.code = v.section_code;

-- 아이별 배지 획득 사실(Fact). 한 번 받은 배지는 관리자가 레슨을 추가해도 유지되며 중복 지급되지 않는다.
CREATE TABLE child_badge (
    id        BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    child_id  BIGINT      NOT NULL,
    badge_id  BIGINT      NOT NULL,
    earned_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_child_badge_child FOREIGN KEY (child_id) REFERENCES child (id),
    CONSTRAINT fk_child_badge_badge FOREIGN KEY (badge_id) REFERENCES badge (id),
    CONSTRAINT uk_child_badge_child_badge UNIQUE (child_id, badge_id)
);

CREATE INDEX idx_child_badge_badge_id ON child_badge (badge_id);
