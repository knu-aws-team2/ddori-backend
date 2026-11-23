-- 행동 카드 묶음. 예: 지진, 비·물
-- code는 코드와 초기 데이터에서 묶음을 가리키는 이름이다. id는 DB가 매번 새로 매기므로 기준으로 쓰지 않는다.
CREATE TABLE action_card_group (
    id   BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(30) NOT NULL,
    CONSTRAINT uk_action_card_group_code UNIQUE (code)
);

-- 묶음 안의 카드 한 장. step 순서대로 보여 준다.
CREATE TABLE action_card (
    id           BIGINT  GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    group_id     BIGINT  NOT NULL,
    step         INTEGER NOT NULL,
    sentence     TEXT    NOT NULL,
    source_quote TEXT    NOT NULL,
    source_url   TEXT    NOT NULL,
    CONSTRAINT fk_action_card_group FOREIGN KEY (group_id) REFERENCES action_card_group (id),
    -- 한 묶음 안에서 같은 순서 번호가 두 번 나오지 않게 한다.
    -- 이 제약이 (group_id, step) 인덱스도 만들어서, group_id로 카드를 찾을 때 그대로 쓰인다.
    CONSTRAINT uk_action_card_group_step UNIQUE (group_id, step),
    CONSTRAINT ck_action_card_step CHECK (step >= 1)
);

-- 재난문자의 재난 종류(DST_SE_NM) → 카드 묶음. 묶음 하나에 재난 종류가 여러 개 붙는다. (예: 비·물 ← 호우, 홍수, 태풍, 산사태)
-- 재난 종류를 기본 키로 둬서 한 재난 종류가 두 묶음에 붙지 않게 한다.
CREATE TABLE action_card_group_disaster_type (
    disaster_type VARCHAR(30) PRIMARY KEY,
    group_id      BIGINT      NOT NULL,
    CONSTRAINT fk_action_card_group_disaster_type_group FOREIGN KEY (group_id) REFERENCES action_card_group (id)
);
