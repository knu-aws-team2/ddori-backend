"""재생 모드용 문자 샘플을 만든다. 로컬에서 손으로 실행하는 스크립트다.

실제 재난문자 API에서 지난 문자를 받아 시연에 쓸 샘플 JSON을 만든다.
- 한국 IP에서만 동작한다. (API가 해외 IP를 막는다.)
- 배포 zip에 넣지 않는다. 수집 Lambda에는 collector.py만 올린다.
- 결과 파일은 커밋하기 전에 사람이 내용을 검토한다.

실행(lambda/ 안에서):
    SAFETYDATA_SERVICE_KEY=... python -m tools.make_replay_samples [--since YYYYMMDD] [--out 경로] [--max-pages 30]

서비스키는 환경변수로만 받고 출력하지 않는다.
"""

import argparse
import json
import os
import re
import sys
import urllib.request
from collections import Counter
from datetime import datetime, timedelta
from pathlib import Path

import collector

DEMO_REGION = "대구광역시 북구"
CARD_TYPES = ("지진", "호우", "홍수", "태풍", "산사태", "화재", "폭염")
EXTRA_TYPES = ("한파", "대설", "산불")
KEEP_FIELDS = ("SN", "MSG_CN", "RCPTN_RGN_NM", "EMRG_STEP_NM", "DST_SE_NM", "DST_SE_ID", "CRT_DT")

ALLOWED_STEPS = ("긴급재난", "안전안내")
DEFAULT_OUT = Path(__file__).resolve().parents[2] / "data" / "disaster-messages" / "replay-samples.json"
DEFAULT_MAX_PAGES = 30
DEFAULT_SINCE_DAYS = 365


def _words(region):
    words = region.split()
    if words and words[-1] == "전체":
        words = words[:-1]
    return words


def receives(region_name, child_region):
    """수신 지역 목록이 child_region을 포함하는지. Spring alert/RegionMatcher의 축약판이다.

    지역을 쉼표로 나누고 단어로 쪼갠 뒤 끝의 "전체"를 뗀다. 한쪽 단어 목록이 다른 쪽의 앞부분이면 받는 것으로 본다.
    """
    child = _words(child_region)
    for region in region_name.split(","):
        words = _words(region)
        n = min(len(words), len(child))
        if n > 0 and words[:n] == child[:n]:
            return True
    return False


def _normalize(text):
    return " ".join(text.split())


def _candidates(items):
    """고를 수 있는 문자를 (원본, to_message 결과) 쌍으로 모은다."""
    result = []
    for item in items:
        if item.get("EMRG_STEP_NM") not in ALLOWED_STEPS:
            continue
        text = str(item.get("MSG_CN") or "")
        # 해제 안내는 위험을 알리는 문자가 아니라서 시연에 맞지 않는다.
        if "훈련" in text or "test" in text.lower() or "해제" in text:
            continue
        message = collector.to_message(item)
        if message is None:
            continue
        # 원본 재난 종류가 태풍인데 본문은 한파 안내인 문자가 있었다. 태풍 행동 카드가 엉뚱하게 붙지 않게 본문을 본다.
        if message["disasterType"] == "태풍" and "태풍" not in text:
            continue
        result.append((item, message))
    return result


def select_samples(items, per_card_type=4, untyped_heavy_rain=2, per_extra_type=2):
    """시연에 쓸 문자를 규칙대로 고른다. 같은 입력이면 같은 결과가 나온다."""
    # 최신순으로 정렬한 뒤, 대구 북구가 받는 문자를 앞으로 보낸다. (정렬이 안정적이라 최신순이 유지된다.)
    pairs = sorted(_candidates(items), key=lambda p: p[1]["issuedAt"], reverse=True)
    pairs.sort(key=lambda p: not receives(p[0].get("RCPTN_RGN_NM") or "", DEMO_REGION))

    seen = set()
    unique = []
    for item, message in pairs:
        body = _normalize(message["message"])
        if body not in seen:
            seen.add(body)
            unique.append((item, message))

    def has_type(item):
        return not collector._is_blank(item.get("DST_SE_NM"))

    selected = []
    for disaster_type in CARD_TYPES:
        matched = [p for p in unique if p[1]["disasterType"] == disaster_type and has_type(p[0])]
        selected.extend(matched[:per_card_type])
    untyped = [p for p in unique if p[1]["disasterType"] == "호우" and not has_type(p[0])]
    selected.extend(untyped[:untyped_heavy_rain])
    for disaster_type in EXTRA_TYPES:
        matched = [p for p in unique if p[1]["disasterType"] == disaster_type and has_type(p[0])]
        selected.extend(matched[:per_extra_type])

    selected.sort(key=lambda p: p[1]["issuedAt"])
    return [{k: item[k] for k in KEEP_FIELDS if k in item} for item, _ in selected]


def main(argv=None):
    parser = argparse.ArgumentParser(description="재생 모드용 문자 샘플을 만든다.")
    default_since = (datetime.now(collector.KST) - timedelta(days=DEFAULT_SINCE_DAYS)).strftime("%Y%m%d")
    parser.add_argument("--since", default=default_since, help="이 날짜(YYYYMMDD)부터 받는다. 기본은 오늘에서 365일 전")
    parser.add_argument("--out", type=Path, default=DEFAULT_OUT, help="결과 JSON 경로")
    parser.add_argument("--max-pages", type=int, default=DEFAULT_MAX_PAGES, help="최대 조회 쪽수")
    args = parser.parse_args(argv)

    if not re.fullmatch(r"\d{8}", args.since):
        parser.error("--since는 YYYYMMDD 형식이어야 한다.")
    if args.max_pages < 1:
        parser.error("--max-pages는 1 이상의 정수여야 한다.")
    service_key = os.environ.get("SAFETYDATA_SERVICE_KEY", "").strip()
    if not service_key:
        print("환경변수 SAFETYDATA_SERVICE_KEY가 없다.", file=sys.stderr)
        return 1

    items = collector.fetch_items(service_key, args.since, urllib.request.urlopen, max_pages=args.max_pages)
    samples = select_samples(items)
    # 고른 샘플이 없으면 기존 결과 파일을 빈 목록으로 덮어쓰지 않는다.
    if not samples:
        print(f"고른 샘플이 없어 파일을 쓰지 않는다. (받은 문자 {len(items)}건)", file=sys.stderr)
        return 1

    args.out.parent.mkdir(parents=True, exist_ok=True)
    with open(args.out, "w", encoding="utf-8") as f:
        json.dump(samples, f, ensure_ascii=False, indent=2)
        f.write("\n")

    print(f"받은 문자 {len(items)}건, 고른 샘플 {len(samples)}건 -> {args.out}")
    for disaster_type, count in Counter(s.get("DST_SE_NM") or "(종류 없음)" for s in samples).items():
        print(f"  {disaster_type}: {count}건")
    print(f"{DEMO_REGION} 수신: {sum(receives(s.get('RCPTN_RGN_NM') or '', DEMO_REGION) for s in samples)}건")
    return 0


if __name__ == "__main__":
    sys.exit(main())
