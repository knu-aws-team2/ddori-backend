-- 지진 옥외대피소. 초기 데이터는 R__seed_shelters.sql이 넣는다. (출처: data/shelters/README.md)
-- 앱에서는 읽기만 하고, 다른 테이블이 이 표의 id를 참조하지 않는다.
CREATE TABLE shelter (
    id          BIGINT           GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- 한글 가나다 순으로 정렬하려고 "C" 정렬 규칙을 쓴다. DB 기본값(en_US.utf8)은 한글을 가나다 순으로 정렬하지 않는다.
    -- "C"는 문자 코드 순서로 비교하고, 유니코드 한글 음절은 가나다 순서로 놓여 있다.
    name        VARCHAR(50)      COLLATE "C" NOT NULL,
    address     VARCHAR(100)     NOT NULL,
    latitude    DOUBLE PRECISION NOT NULL,
    longitude   DOUBLE PRECISION NOT NULL,
    -- 원본 데이터의 유형. 예: 운동장, 공원
    type        VARCHAR(20)      NOT NULL,
    -- 아이 지역(child.region_name)과 같은 형식. 예: 대구광역시 북구
    region_name VARCHAR(50)      NOT NULL,
    CONSTRAINT ck_shelter_latitude CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_shelter_longitude CHECK (longitude BETWEEN -180 AND 180)
);

-- 아이 지역으로 대피소를 찾는다. (WHERE region_name = ? ORDER BY name)
CREATE INDEX idx_shelter_region_name_name ON shelter (region_name, name);
