-- 훈련 섹션 (재난 유형 1개 = 섹션 1개). 행동 카드 묶음과 동일한 4개 재난 묶음을 쓴다.
-- code는 시드와 코드에서 섹션을 안정적으로 가리키는 이름이다.
CREATE TABLE training_section (
    id             BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code           VARCHAR(30)  NOT NULL,
    title          VARCHAR(100) NOT NULL,
    disaster_group VARCHAR(30)  NOT NULL,
    display_order  INTEGER      NOT NULL,
    CONSTRAINT uk_training_section_code UNIQUE (code),
    CONSTRAINT uk_training_section_display_order UNIQUE (display_order),
    CONSTRAINT ck_training_section_display_order CHECK (display_order >= 1)
);

-- 섹션 안의 레슨(단계). step 순서대로 학습 경로에 배치한다.
-- topic은 추후 AI 문제 생성(#44)에서 Knowledge Base 근거 검색어로 쓴다.
CREATE TABLE training_lesson (
    id         BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    section_id BIGINT       NOT NULL,
    step       INTEGER      NOT NULL,
    title      VARCHAR(100) NOT NULL,
    topic      VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT fk_training_lesson_section FOREIGN KEY (section_id) REFERENCES training_section (id),
    -- 한 섹션 안에서 같은 단계 번호가 중복되지 않게 하며, (section_id, step) 조회 인덱스 역할도 겸한다.
    CONSTRAINT uk_training_lesson_section_step UNIQUE (section_id, step),
    CONSTRAINT ck_training_lesson_step CHECK (step >= 1)
);

-- 레슨 안의 훈련 문제. 검수를 통과한 문제만 저장하므로 검수 상태 컬럼은 두지 않는다.
-- 난이도 컬럼도 두지 않고, 레슨 순서(앞쪽 OX → 뒤쪽 객관식·순서 맞추기)로 난이도를 올린다.
CREATE TABLE training_question (
    id             BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    lesson_id      BIGINT       NOT NULL,
    question_order INTEGER      NOT NULL,
    type           VARCHAR(20)  NOT NULL,
    question       TEXT         NOT NULL,
    options        JSONB        NOT NULL,
    answer         JSONB        NOT NULL,
    explanation    TEXT         NOT NULL,
    source_id      VARCHAR(100) NOT NULL,
    source_quote   TEXT         NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL,
    CONSTRAINT fk_training_question_lesson FOREIGN KEY (lesson_id) REFERENCES training_lesson (id),
    -- 한 레슨 안에서 문제 순서(1~4)가 중복되지 않게 하며, (lesson_id, question_order) 조회 인덱스 역할도 겸한다.
    CONSTRAINT uk_training_question_lesson_order UNIQUE (lesson_id, question_order),
    CONSTRAINT ck_training_question_order CHECK (question_order BETWEEN 1 AND 4),
    CONSTRAINT ck_training_question_type CHECK (type IN ('OX', 'MULTIPLE_CHOICE', 'ORDERING')),
    CONSTRAINT ck_training_question_options_array CHECK (
        jsonb_typeof(options) = 'array' AND jsonb_array_length(options) >= 2),
    CONSTRAINT ck_training_question_answer_array CHECK (
        jsonb_typeof(answer) = 'array' AND jsonb_array_length(answer) >= 1),
    -- 정답은 보기 문자열 그대로여야 채점할 수 있다. 순서 맞추기는 정답이 보기 전체의 순서다.
    CONSTRAINT ck_training_question_answer_in_options CHECK (answer <@ options),
    CONSTRAINT ck_training_question_ordering_answer_length CHECK (
        type <> 'ORDERING' OR jsonb_array_length(answer) = jsonb_array_length(options))
);

-- 아이별 레슨 완료 기록(Fact). 레슨 상태(COMPLETED/AVAILABLE/LOCKED)와 섹션 진행률은 이 기록으로 계산한다.
CREATE TABLE training_lesson_completion (
    id           BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    child_id     BIGINT      NOT NULL,
    lesson_id    BIGINT      NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_training_lesson_completion_child FOREIGN KEY (child_id) REFERENCES child (id),
    CONSTRAINT fk_training_lesson_completion_lesson FOREIGN KEY (lesson_id) REFERENCES training_lesson (id),
    -- 아이 한 명은 레슨 하나당 완료 기록 한 줄을 갖는다. (child_id, lesson_id) 인덱스가 아이별 완료 조회를 덮는다.
    CONSTRAINT uk_training_lesson_completion_child_lesson UNIQUE (child_id, lesson_id)
);

-- PostgreSQL은 외래 키 컬럼에 인덱스를 자동으로 만들지 않는다.
CREATE INDEX idx_training_lesson_completion_lesson_id ON training_lesson_completion (lesson_id);
