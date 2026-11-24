"""재난문자 수집 Lambda.

EventBridge Scheduler가 정해진 주기로 실행한다. SOURCE 환경변수로 두 모드 중 하나를 고른다. 받는 쪽은 Spring Boot(EC2)다.

api 모드(기본): 재난안전데이터공유플랫폼 긴급재난문자 API(DSSP-IF-00247)에서 최근 재난문자를 가져와
문자마다 SQS 메시지 1개로 보낸다.

replay 모드: API에 연결할 수 없는 환경에서 쓴다. S3에 올려 둔 문자 샘플 중 REPLAY_COUNT건을 골라
지금 발송된 것처럼 SQS로 보낸다.

같은 문자가 여러 번 보내져도 괜찮다. 실행마다 최근 목록을 다시 보내므로 같은 문자가 여러 번 들어간다.
중복 제거는 Spring Boot가 일련번호(serialNumber, DB UNIQUE)로 한다. 그래서 이 Lambda는 "어디까지 보냈는지"를 기억하지 않는다.

환경변수:
    SOURCE                  api 또는 replay (선택, 기본 api)
    DISASTER_SQS_QUEUE_URL  보낼 SQS 큐 URL (필수)
    SAFETYDATA_SERVICE_KEY  재난문자 API 서비스키 (api 모드만 필수, 비밀값)
    LOOKBACK_MINUTES        지금부터 몇 분 전까지 생성된 문자를 보낼지 (api 모드, 선택, 기본 60)
    REPLAY_S3_BUCKET        샘플이 든 S3 버킷 (replay 모드 필수)
    REPLAY_S3_KEY           샘플 객체 키 (replay 모드, 선택, 기본 replay/disaster-messages.json)
    REPLAY_COUNT            한 번에 재생할 문자 수 (replay 모드, 선택, 기본 1)
"""

import json
import logging
import os
import random
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta, timezone

API_URL = "https://www.safetydata.go.kr/V2/api/DSSP-IF-00247"
KST = timezone(timedelta(hours=9))

# API에 문자가 올라오기까지 생성 시각(CRT_DT)보다 약 10분 늦다. (docs ADR 0001)
# 60분이면 늦게 올라온 문자도 놓치지 않으면서 한 번에 보내는 양이 적다.
DEFAULT_LOOKBACK_MINUTES = 60

NUM_OF_ROWS = 1000
MAX_PAGES = 10
REQUEST_TIMEOUT_SECONDS = 10
SQS_BATCH_SIZE = 10  # SQS SendMessageBatch 한 번에 보낼 수 있는 최대 개수

REPLAY_SERIAL_PREFIX = "REPLAY-"
MAX_SERIAL_NUMBER_LENGTH = 50  # Spring의 serial_number 컬럼 길이
DEFAULT_REPLAY_S3_KEY = "replay/disaster-messages.json"
DEFAULT_REPLAY_COUNT = 1

# API 응답 필드 -> SQS 메시지 필드. Spring의 DisasterMessage 필드 이름과 같다.
FIELD_MAP = {
    "SN": "serialNumber",
    "MSG_CN": "message",
    "RCPTN_RGN_NM": "regionName",
    "EMRG_STEP_NM": "emergencyStep",
    "DST_SE_NM": "disasterType",
}

# CRT_DT 형식이 문서마다 달라서 둘 다 받는다. 시간대 표시가 없어서 한국 시간으로 본다.
CRT_DT_FORMATS = (
    "%Y/%m/%d %H:%M:%S",
    "%Y-%m-%d %H:%M:%S",
    "%Y/%m/%d %H:%M:%S.%f",
    "%Y-%m-%d %H:%M:%S.%f",
)

logger = logging.getLogger()
logger.setLevel(logging.INFO)

_sqs_client = None
_s3_client = None


class DisasterApiError(Exception):
    """재난문자 API 호출이나 응답이 잘못됐을 때. 메시지에 서비스키나 요청 URL을 넣지 않는다."""


def lambda_handler(event, context):
    source = os.environ.get("SOURCE", "").strip() or "api"
    if source == "api":
        return _run_api()
    if source == "replay":
        return _run_replay()
    raise RuntimeError(f"환경변수 SOURCE는 api 또는 replay여야 한다. SOURCE={source}")


def _run_api():
    service_key = _required_env("SAFETYDATA_SERVICE_KEY")
    queue_url = _required_env("DISASTER_SQS_QUEUE_URL")
    lookback_minutes = int(os.environ.get("LOOKBACK_MINUTES", DEFAULT_LOOKBACK_MINUTES))

    return collect(
        service_key=service_key,
        queue_url=queue_url,
        now=datetime.now(KST),
        lookback_minutes=lookback_minutes,
        urlopen=urllib.request.urlopen,
        sqs=_get_sqs_client(),
    )


def _run_replay():
    queue_url = _required_env("DISASTER_SQS_QUEUE_URL")
    bucket = _required_env("REPLAY_S3_BUCKET")
    key = os.environ.get("REPLAY_S3_KEY", "").strip() or DEFAULT_REPLAY_S3_KEY
    count = _replay_count()

    items = load_samples(_get_s3_client(), bucket, key)
    return replay(queue_url, datetime.now(KST), items, count, _get_sqs_client())


def _replay_count():
    raw = os.environ.get("REPLAY_COUNT", "").strip()
    if not raw:
        return DEFAULT_REPLAY_COUNT
    try:
        count = int(raw)
    except ValueError:
        count = 0
    if count < 1:
        raise RuntimeError("환경변수 REPLAY_COUNT는 1 이상의 정수여야 한다.")
    return count


def collect(service_key, queue_url, now, lookback_minutes, urlopen, sqs):
    since = now - timedelta(minutes=lookback_minutes)
    items = fetch_items(service_key, since.strftime("%Y%m%d"), urlopen)

    messages = []
    for item in items:
        message = to_message(item)
        if message is not None and datetime.fromisoformat(message["issuedAt"]) >= since:
            messages.append(message)

    sent = send_messages(sqs, queue_url, messages)
    logger.info("재난문자 수집 완료 fetched=%d sent=%d since=%s", len(items), sent, since.isoformat())
    return {"fetched": len(items), "sent": sent}


def fetch_items(service_key, crt_dt, urlopen, max_pages=MAX_PAGES):
    """crt_dt(yyyyMMdd)부터 지금까지 생성된 재난문자를 모두 가져온다. max_pages쪽까지만 읽는다."""
    items = []
    for page_no in range(1, max_pages + 1):
        query = urllib.parse.urlencode({
            "serviceKey": service_key,
            "returnType": "json",
            "pageNo": page_no,
            "numOfRows": NUM_OF_ROWS,
            "crtDt": crt_dt,
        })
        page_items, total_count = parse_response(_get_json(f"{API_URL}?{query}", urlopen))
        items.extend(page_items)
        if len(page_items) < NUM_OF_ROWS or len(items) >= total_count:
            return items
    logger.warning("재난문자가 %d쪽을 넘어서 나머지는 가져오지 않았다. count=%d", max_pages, len(items))
    return items


def parse_response(data):
    """API 응답(JSON)에서 (문자 목록, 전체 개수)를 꺼낸다."""
    if not isinstance(data, dict):
        raise DisasterApiError("응답이 JSON 객체가 아니다.")
    header = data.get("header") or {}
    result_code = header.get("resultCode")
    if result_code != "00":
        raise DisasterApiError(f"API 오류 resultCode={result_code} resultMsg={header.get('resultMsg')}")

    body = data.get("body") or []
    if not isinstance(body, list):
        raise DisasterApiError("응답 body가 목록이 아니다.")
    try:
        total_count = int(data.get("totalCount") or len(body))
    except (TypeError, ValueError):
        total_count = len(body)
    return body, total_count


def to_message(item):
    """API 문자 한 건을 SQS 메시지 본문(dict)으로 바꾼다. 필수값이 없거나 형식이 틀리면 None.

    재난 종류(DST_SE_NM)만은 비어 있어도 건너뛰지 않고 본문으로 추정한다. (infer_disaster_type)
    """
    serial_number = item.get("SN")
    message = {}
    for api_field, message_field in FIELD_MAP.items():
        value = item.get(api_field)
        if _is_blank(value):
            if api_field == "DST_SE_NM":
                continue
            logger.warning("필수값이 없는 재난문자를 건너뛴다 SN=%s field=%s", serial_number, api_field)
            return None
        message[message_field] = str(value)

    if "disasterType" not in message:
        message["disasterType"] = infer_disaster_type(message["message"])
        logger.info("재난 종류가 없는 재난문자를 본문으로 추정했다 SN=%s disasterType=%s",
                    serial_number, message["disasterType"])

    issued_at = parse_crt_dt(item.get("CRT_DT"))
    if issued_at is None:
        logger.warning("생성일시 형식이 틀린 재난문자를 건너뛴다 SN=%s CRT_DT=%s", serial_number, item.get("CRT_DT"))
        return None
    message["issuedAt"] = issued_at.isoformat()
    return message


def infer_disaster_type(text):
    """재난 종류(DST_SE_NM)가 빈 문자의 종류를 본문으로 추정한다.

    1년치(19,602건)를 조회해 보니 기상청이 직접 보낸 41건이 DST_SE_NM null, DST_SE_ID "X"였다.
    - "50mm/h 이상 강한 비" 30건(긴급재난) -> 호우
    - "5cm/h 이상 강한 눈" 11건(안전안내) -> 대설
    호우 기본 문장과 행동 카드를 받게 하려고 "기타" 대신 추정한다. 단서가 없으면 "기타"다.
    """
    if "mm/h" in text:
        return "호우"
    if "cm/h" in text:
        return "대설"
    return "기타"


def _is_blank(value):
    return value is None or str(value).strip() == ""


def parse_crt_dt(value):
    if not isinstance(value, str):
        return None
    for fmt in CRT_DT_FORMATS:
        try:
            return datetime.strptime(value.strip(), fmt).replace(tzinfo=KST)
        except ValueError:
            continue
    return None


def send_messages(sqs, queue_url, messages):
    """문자마다 SQS 메시지 1개로 보낸다. 호출 수를 줄이려고 10개씩 묶어서 보낸다."""
    failed_serial_numbers = []
    for start in range(0, len(messages), SQS_BATCH_SIZE):
        batch = messages[start:start + SQS_BATCH_SIZE]
        response = sqs.send_message_batch(
            QueueUrl=queue_url,
            Entries=[
                {"Id": str(index), "MessageBody": json.dumps(message, ensure_ascii=False)}
                for index, message in enumerate(batch)
            ],
        )
        for failed in response.get("Failed", []):
            failed_serial_numbers.append(batch[int(failed["Id"])]["serialNumber"])

    if failed_serial_numbers:
        # 다음 실행 때 같은 문자를 다시 보내므로 여기서 재시도하지 않는다. 실패는 CloudWatch에서 보이게 예외로 남긴다.
        raise RuntimeError(f"SQS 전송 실패 {len(failed_serial_numbers)}건 serialNumbers={failed_serial_numbers}")
    return len(messages)


def replay_serial_number(sn, now):
    """재생용 일련번호. 같은 분에는 같은 번호라서 Spring이 중복으로 걸러내고, 분이 바뀌면 새 문자로 받는다."""
    return f"{REPLAY_SERIAL_PREFIX}{sn}-{now.astimezone(KST).strftime('%Y%m%d%H%M')}"


def to_replay_message(item, now):
    """저장해 둔 문자 한 건을 재생용 SQS 메시지로 바꾼다. 일련번호와 발송시각만 지금 기준으로 바꾼다.

    원본이 필수값이 없거나 재생용 일련번호가 50자를 넘으면 None.
    """
    message = to_message(item)
    if message is None:
        return None
    now_kst = now.astimezone(KST)
    message["serialNumber"] = replay_serial_number(item.get("SN"), now_kst)
    if len(message["serialNumber"]) > MAX_SERIAL_NUMBER_LENGTH:
        logger.warning("재생용 일련번호가 %d자를 넘어서 건너뛴다 SN=%s", MAX_SERIAL_NUMBER_LENGTH, item.get("SN"))
        return None
    message["issuedAt"] = now_kst.replace(microsecond=0).isoformat()
    return message


def load_samples(s3, bucket, key):
    """S3에 올려 둔 문자 샘플(JSON 배열)을 그대로 읽는다."""
    samples = json.loads(s3.get_object(Bucket=bucket, Key=key)["Body"].read())
    if not isinstance(samples, list):
        raise ValueError("샘플이 JSON 배열이 아니다.")
    return samples


def pick_samples(items, now, count):
    """분마다 정해진 샘플을 고른다. 같은 분에 다시 실행되면 같은 문자가 나간다.

    Scheduler의 재시도는 1~2분 뒤라 분이 바뀌어 다른 문자가 나갈 수 있다. count가 1이면 전송이 실패해 보낸 문자가
    없을 때만 재시도되므로 알림이 중복되지는 않는다.
    """
    return random.Random(int(now.timestamp()) // 60).sample(items, min(count, len(items)))


def replay(queue_url, now, items, count, sqs):
    """저장해 둔 문자 중 count개를 골라 지금 발송된 것처럼 SQS로 보낸다."""
    messages = [m for m in (to_replay_message(item, now) for item in items) if m is not None]
    if not messages:
        raise RuntimeError("재생할 수 있는 샘플이 없다.")
    sent = send_messages(sqs, queue_url, pick_samples(messages, now, count))
    logger.info("재난문자 재생 완료 samples=%d sent=%d", len(messages), sent)
    return {"samples": len(messages), "sent": sent}


def _get_json(url, urlopen):
    # 예외를 그대로 던지면 요청 URL(서비스키 포함)이 로그에 남을 수 있어서, 원인 종류만 담아 새로 던진다.
    try:
        with urlopen(url, timeout=REQUEST_TIMEOUT_SECONDS) as response:
            raw = response.read()
    except urllib.error.HTTPError as e:
        raise DisasterApiError(f"API HTTP 오류 status={e.code}") from None
    except (urllib.error.URLError, TimeoutError, OSError) as e:
        raise DisasterApiError(f"API 연결 실패 cause={type(e).__name__}") from None

    try:
        return json.loads(raw)
    except ValueError:
        raise DisasterApiError("API 응답이 JSON이 아니다.") from None


def _required_env(name):
    value = os.environ.get(name, "").strip()
    if not value:
        raise RuntimeError(f"환경변수 {name}가 없다.")
    return value


def _get_sqs_client():
    # boto3는 Lambda 런타임에 들어 있다. 테스트에서는 이 함수를 쓰지 않아 boto3 없이 돈다.
    global _sqs_client
    if _sqs_client is None:
        import boto3
        _sqs_client = boto3.client("sqs")
    return _sqs_client


def _get_s3_client():
    global _s3_client
    if _s3_client is None:
        import boto3
        _s3_client = boto3.client("s3")
    return _s3_client
