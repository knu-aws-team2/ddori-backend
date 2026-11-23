# 국민행동요령 원문

행동 카드([ALERT-03](https://github.com/knu-aws-team2/docs/blob/main/FEATURES.md#alert-03-따라-하기-행동-카드))의 근거 문서다. 나중에 훈련 문제 생성과 Q&A의 RAG 문서(S3, Knowledge Bases)로도 쓴다. ([ADR 0002](https://github.com/knu-aws-team2/docs/blob/main/decisions/0002-training-content.md#영향-및-검증할-사항))

## 출처

- [국민안전24](https://www.safekorea.go.kr)(행정안전부) 국민행동요령을 재난 종류마다 한 파일로 옮겼다.
- 원문 문장은 고치지 않았다. 오탈자도 원문 그대로 두었다.
- 동영상, 그림, 대피소 안내는 옮기지 않았다.
- 파일 머리에 출처 URL, 가져온 날짜, 소관부서를 적었다.
- 국민안전24 페이지에는 공공누리 표시가 없다. 카드에서는 아이 말투로 바꿔 쓰되, 카드마다 근거 원문 문장과 출처 URL을 남긴다. (2026-11-23 팀 결정)

## 파일과 카드 묶음

MVP 카드 묶음은 4개다. 재난문자의 재난 종류(`DST_SE_NM`)로 카드 묶음을 고른다. 값 분포는 [#26 코멘트](https://github.com/knu-aws-team2/backend/issues/26#issuecomment-7101465149)에 있다.

| 카드 묶음 | `DST_SE_NM` | 원문 파일 |
|---|---|---|
| 지진 | `지진` | [earthquake.md](earthquake.md) |
| 비·물 | `호우`, `홍수`, `태풍`, `산사태` | [heavy-rain.md](heavy-rain.md), [flood.md](flood.md), [typhoon.md](typhoon.md), [landslide.md](landslide.md) |
| 불 | `화재` | [fire.md](fire.md) |
| 더위 | `폭염` | [heat-wave.md](heat-wave.md) |

- 표에 없는 값(`기타` 등)은 카드 없이 기본 문장만 보여 준다.
- `DST_SE_NM`이 비어 있는 기상청 문자는 수집 Lambda가 본문으로 채운다. `mm/h`가 있으면 `호우`(비·물 카드), `cm/h`가 있으면 `대설`, 나머지는 `기타`다. ([#24](https://github.com/knu-aws-team2/backend/pull/24))
- 아이 말투로 바꾼 카드 문장은 [action-cards/cards.md](../action-cards/cards.md)에 있다.

## 원문을 다시 가져올 때

국민안전24 페이지(`https://www.safekorea.go.kr/safekorea-kor/acts/nacts/action-guide.do?category={유형}&menuSn=4`)는 서버에서 그린 HTML이다. 원문이 바뀌면 파일을 새로 옮기고 `retrieved_at`을 고친다. 이미 만든 카드의 근거 문장이 바뀌었는지도 확인한다.
