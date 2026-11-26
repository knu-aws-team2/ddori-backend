-- 행동 카드 초기 데이터. data/action-cards/cards.md에서 만들었다. 카드 문장을 바꿀 때는 cards.md와 이 파일을 같이 고친다.
-- 이름이 R__로 시작하는 반복 마이그레이션이라, 내용이 바뀌면 Flyway가 다음 실행 때 다시 돌린다.
-- 그래서 처음에 기존 데이터를 지우고 전부 다시 넣는다. 다른 테이블이 카드 id를 참조하지 않아서 지워도 된다.

DELETE FROM action_card_group_disaster_type;
DELETE FROM action_card;
DELETE FROM action_card_group;

INSERT INTO action_card_group (code, name) VALUES
    ('EARTHQUAKE', '지진'),
    ('WATER', '비·물'),
    ('FIRE', '불'),
    ('HEAT', '더위');

INSERT INTO action_card_group_disaster_type (disaster_type, group_id)
SELECT v.disaster_type, g.id
FROM (VALUES
    ('지진', 'EARTHQUAKE'),
    ('호우', 'WATER'),
    ('홍수', 'WATER'),
    ('태풍', 'WATER'),
    ('산사태', 'WATER'),
    ('화재', 'FIRE'),
    ('폭염', 'HEAT')
     ) AS v (disaster_type, group_code)
JOIN action_card_group g ON g.code = v.group_code;

INSERT INTO action_card (group_id, step, sentence, source_quote, source_url)
SELECT g.id, v.step, v.sentence, v.source_quote, v.source_url
FROM (VALUES
    ('EARTHQUAKE', 1, '책상 밑으로 들어가 다리를 잡아요',
     '책상 아래로 들어가 책상 다리를 꼭 잡습니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=earthQuake&menuSn=4'),
    ('EARTHQUAKE', 2, '흔들림이 멈추면 계단으로 나가요',
     '건물 밖으로 나갈 때에는 계단을 이용하여 신속하게 이동합니다. (엘리베이터 사용 금지)',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=earthQuake&menuSn=4'),
    ('EARTHQUAKE', 3, '가방이나 손으로 머리를 감싸요',
     '건물 밖에서는 가방이나 손으로 머리를 보호하며, 건물과 거리를 두고 주위를 살피며 대피합니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=earthQuake&menuSn=4'),
    ('EARTHQUAKE', 4, '운동장처럼 넓은 곳으로 가요',
     '떨어지는 물건에 유의하며 신속하게 운동장이나 공원 등 넓은 공간으로 대피합니다.(차량 이용 금지)',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=earthQuake&menuSn=4'),
    ('WATER', 1, '밖으로 나가지 말고 안에 있어요',
     '실내에서는 문과 창문을 닫고, 외출을 하지 않으며, TV, 라디오, 인터넷 등을 통해 기상 상황을 확인합니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=heavyRain&menuSn=4'),
    ('WATER', 2, '창문과 물가에서 멀리 떨어져요',
     '건물의 출입문, 창문은 닫아서 파손되지 않도록 하고, 창문이나 유리문에서 되도록 떨어져 있도록 합니다. 산간·계곡, 하천변, 해안가 등 급류에 휩쓸릴 수 있는 지역에 접근하지 말고, 빠르게 벗어납니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=typhoon&menuSn=4'),
    ('WATER', 3, '젖은 손으로 전기를 만지지 않아요',
     '물에 젖은 손으로 절대 전기 시설을 만지지 않습니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=heavyRain&menuSn=4'),
    ('WATER', 4, '물이 차오르면 높은 곳으로 가요',
     '건물 안에 물이 조금이라도 차오를 경우 즉시 높은 곳 혹은 주변 대피장소로 이동합니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=heavyRain&menuSn=4'),
    ('FIRE', 1, '불이 나면 "불이야!" 외쳐요',
     '불이 난 것을 발견하면 “불이야!”라고 소리치거나 비상벨을 눌러 주변에 알리도록 합니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=fires&menuSn=4'),
    ('FIRE', 2, '문 손잡이가 뜨거우면 열지 않아요',
     '손등으로 출입문 손잡이를 만져보아 손잡이가 따뜻하거나 뜨거우면 문 반대쪽에 불이 난 것이므로 문을 열지 않습니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=fires&menuSn=4'),
    ('FIRE', 3, '몸을 낮추고 계단으로 나가요',
     '계단을 이용해 낮은 자세로 지상층, 옥상 등 안전한 장소로 대피한다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=fires&menuSn=4'),
    ('FIRE', 4, '밖에 나온 뒤 119에 전화해요',
     '안전하게 대피한 후 119에 신고합니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=fires&menuSn=4'),
    ('HEAT', 1, '되도록 밖에서 놀지 않아요',
     '야외활동을 최대한 자제하고, 외출이 꼭 필요한 경우에는 창이 넓은 모자와 가벼운 옷차림을 하고 물병을 반드시 휴대합니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=heatWave&menuSn=4'),
    ('HEAT', 2, '물을 자주 많이 마셔요',
     '물을 많이 마시고, 카페인이 들어간 음료나 주류는 마시지 않습니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=heatWave&menuSn=4'),
    ('HEAT', 3, '나갈 때는 모자와 물병을 챙겨요',
     '야외활동을 최대한 자제하고, 외출이 꼭 필요한 경우에는 창이 넓은 모자와 가벼운 옷차림을 하고 물병을 반드시 휴대합니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=heatWave&menuSn=4'),
    ('HEAT', 4, '어지러우면 시원한 곳에서 쉬어요',
     '현기증, 메스꺼움, 두통, 근육경련 등의 증세가 보이는 경우에는 시원한 곳으로 이동하여 휴식을 취하고 시원한 음료를 천천히 마십니다.',
     'https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=heatWave&menuSn=4')
     ) AS v (group_code, step, sentence, source_quote, source_url)
JOIN action_card_group g ON g.code = v.group_code;
