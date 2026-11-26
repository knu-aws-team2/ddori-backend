# 행동 카드 문장

> **상태: 검수 완료** (2026-11-24, [#28](https://github.com/knu-aws-team2/backend/pull/28)에서 팀원이 원문과 대조). DB 초기 데이터(`R__seed_action_cards.sql`)로 옮긴다. ([#11](https://github.com/knu-aws-team2/backend/issues/11))

재난 알림을 받은 아이가 한 장씩 따라 하는 카드다. ([ALERT-03](https://github.com/knu-aws-team2/docs/blob/main/FEATURES.md#alert-03-따라-하기-행동-카드)) 카드마다 근거 원문 문장을 그대로 붙였다. 원문 파일은 [action-guides](../action-guides/)에 있다.

## 쓰는 규칙

- 묶음마다 4단계로 간추리고, 모바일 카드 한 줄에 들어가도록 짧고 쉬운 해요체로 쓴다.
- 원문에 없는 행동이나 이유를 더하지 않는다.
- 아이가 혼자 하기 어려운 일(가스·전기 차단, 소화기, 운전, 농사·배 일)과 평소 대비는 뺐다.
- 긴급 상황에서 아이가 바로 따라 할 수 있는 핵심 행동만 남긴다.

## 지진

`DST_SE_NM`: `지진` · 출처: [국민안전24 지진](https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=earthQuake&menuSn=4)

| # | 아이 문장 | 근거 원문 | 원문 위치 |
|---|---|---|---|
| 1 | 책상 밑으로 들어가 다리를 잡아요 | 책상 아래로 들어가 책상 다리를 꼭 잡습니다. | [earthquake.md](../action-guides/earthquake.md) 장소에 따라 > 학교에 있을 경우 |
| 2 | 흔들림이 멈추면 계단으로 나가요 | 건물 밖으로 나갈 때에는 계단을 이용하여 신속하게 이동합니다. (엘리베이터 사용 금지) | earthquake.md 건물 밖으로 나갈 때는? |
| 3 | 가방이나 손으로 머리를 감싸요 | 건물 밖에서는 가방이나 손으로 머리를 보호하며, 건물과 거리를 두고 주위를 살피며 대피합니다. | earthquake.md 건물 밖으로 나왔을 때는? |
| 4 | 운동장처럼 넓은 곳으로 가요 | 떨어지는 물건에 유의하며 신속하게 운동장이나 공원 등 넓은 공간으로 대피합니다.(차량 이용 금지) | earthquake.md 대피 장소를 찾을 때는? |

## 비·물

`DST_SE_NM`: `호우`, `홍수`, `태풍`, `산사태` · 출처: 국민안전24 [호우](https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=heavyRain&menuSn=4), [홍수](https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=flood&menuSn=4), [태풍](https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=typhoon&menuSn=4), [산사태](https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=landSlide&menuSn=4)

| # | 아이 문장 | 근거 원문 | 원문 위치 |
|---|---|---|---|
| 1 | 밖으로 나가지 말고 안에 있어요 | 실내에서는 문과 창문을 닫고, 외출을 하지 않으며, TV, 라디오, 인터넷 등을 통해 기상 상황을 확인합니다. | [heavy-rain.md](../action-guides/heavy-rain.md) 호우 |
| 2 | 창문과 물가에서 멀리 떨어져요 | 건물의 출입문, 창문은 닫아서 파손되지 않도록 하고, 창문이나 유리문에서 되도록 떨어져 있도록 합니다. 산간·계곡, 하천변, 해안가 등 급류에 휩쓸릴 수 있는 지역에 접근하지 말고, 빠르게 벗어납니다. | [typhoon.md](../action-guides/typhoon.md) 태풍 특보 중 |
| 3 | 젖은 손으로 전기를 만지지 않아요 | 물에 젖은 손으로 절대 전기 시설을 만지지 않습니다. | heavy-rain.md 호우특보 중 |
| 4 | 물이 차오르면 높은 곳으로 가요 | 건물 안에 물이 조금이라도 차오를 경우 즉시 높은 곳 혹은 주변 대피장소로 이동합니다. | heavy-rain.md 호우특보 중 |

## 불

`DST_SE_NM`: `화재` · 출처: [국민안전24 화재](https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=fires&menuSn=4)

| # | 아이 문장 | 근거 원문 | 원문 위치 |
|---|---|---|---|
| 1 | 불이 나면 "불이야!" 외쳐요 | 불이 난 것을 발견하면 “불이야!”라고 소리치거나 비상벨을 눌러 주변에 알리도록 합니다. | [fire.md](../action-guides/fire.md) 불을 발견했을 때 |
| 2 | 문 손잡이가 뜨거우면 열지 않아요 | 손등으로 출입문 손잡이를 만져보아 손잡이가 따뜻하거나 뜨거우면 문 반대쪽에 불이 난 것이므로 문을 열지 않습니다. | fire.md 화재가 울릴 때 |
| 3 | 몸을 낮추고 계단으로 나가요 | 계단을 이용해 낮은 자세로 지상층, 옥상 등 안전한 장소로 대피한다. | fire.md 아파트 화재 > 자기집 화재 시 |
| 4 | 밖에 나온 뒤 119에 전화해요 | 안전하게 대피한 후 119에 신고합니다. | fire.md 화재가 울릴 때 |

## 더위

`DST_SE_NM`: `폭염` · 출처: [국민안전24 폭염](https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category=heatWave&menuSn=4)

| # | 아이 문장 | 근거 원문 | 원문 위치 |
|---|---|---|---|
| 1 | 되도록 밖에서 놀지 않아요 | 야외활동을 최대한 자제하고, 외출이 꼭 필요한 경우에는 창이 넓은 모자와 가벼운 옷차림을 하고 물병을 반드시 휴대합니다. | [heat-wave.md](../action-guides/heat-wave.md) 폭염발생 시 > 일반 가정 |
| 2 | 물을 자주 많이 마셔요 | 물을 많이 마시고, 카페인이 들어간 음료나 주류는 마시지 않습니다. | heat-wave.md 폭염발생 시 > 일반 가정 |
| 3 | 나갈 때는 모자와 물병을 챙겨요 | 야외활동을 최대한 자제하고, 외출이 꼭 필요한 경우에는 창이 넓은 모자와 가벼운 옷차림을 하고 물병을 반드시 휴대합니다. | heat-wave.md 폭염발생 시 > 일반 가정 |
| 4 | 어지러우면 시원한 곳에서 쉬어요 | 현기증, 메스꺼움, 두통, 근육경련 등의 증세가 보이는 경우에는 시원한 곳으로 이동하여 휴식을 취하고 시원한 음료를 천천히 마십니다. | heat-wave.md 폭염발생 시 > 일반 가정 |

## 검수 기록

- 2026-11-24 [#28](https://github.com/knu-aws-team2/backend/pull/28): 팀원 1명이 카드마다 근거 원문과 원문 위치를 대조했다. 불 묶음의 상황 조건, 문이 뜨거울 때의 행동, "~하지 않아요"를 할 행동으로 바꾸기 등을 반영했다.
- 같은 PR에서 정한 것: 지진 1·2번 합치기, 더위 "차 안" 카드 빼기, 불 1번 줄이기.
- 2026-11-26: "따라 해요" 카드가 너무 길고 단계가 많다는 피드백을 반영해 모든 묶음을 핵심 4단계, 모바일 1줄 길이(공백 포함 19자 이내)로 간추렸다. (총 31장 → 16장)
