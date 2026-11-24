import io
import json
import urllib.error
import urllib.parse
from datetime import datetime
from unittest.mock import Mock

import pytest

import collector
from collector import KST, DisasterApiError


def api_item(sn=218001, crt_dt="2026/11/20 10:15:00", **overrides):
    item = {
        "SN": sn,
        "MSG_CN": "[행정안전부] 대구 북구 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.",
        "RCPTN_RGN_NM": "대구광역시 북구",
        "EMRG_STEP_NM": "긴급재난",
        "DST_SE_NM": "지진",
        "CRT_DT": crt_dt,
        "REG_YMD": "2026/11/20 10:25:00",
    }
    item.update(overrides)
    return item


def api_response(items, total_count=None, result_code="00"):
    return {
        "header": {"resultCode": result_code, "resultMsg": "NORMAL SERVICE", "errorMsg": None},
        "numOfRows": collector.NUM_OF_ROWS,
        "pageNo": 1,
        "totalCount": len(items) if total_count is None else total_count,
        "body": items,
    }


class FakeUrlopen:
    """urllib.request.urlopen 대신 쓴다. 쪽마다 정해 둔 응답을 돌려주고 요청 URL을 기록한다."""

    def __init__(self, *pages):
        self.pages = list(pages)
        self.urls = []

    def __call__(self, url, timeout):
        self.urls.append(url)
        return io.BytesIO(json.dumps(self.pages.pop(0), ensure_ascii=False).encode("utf-8"))


# --- API 응답 파싱 ---

def test_정상_응답에서_문자_목록과_전체_개수를_꺼낸다():
    items, total = collector.parse_response(api_response([api_item(1), api_item(2)]))

    assert [i["SN"] for i in items] == [1, 2]
    assert total == 2


def test_body가_null이면_빈_목록이다():
    data = api_response([])
    data["body"] = None

    items, total = collector.parse_response(data)

    assert items == []
    assert total == 0


def test_결과_코드가_00이_아니면_예외를_던진다():
    data = {"header": {"resultCode": "30", "resultMsg": "SERVICE KEY IS NOT REGISTERED ERROR"}, "body": None}

    with pytest.raises(DisasterApiError, match="resultCode=30"):
        collector.parse_response(data)


def test_요청에_서비스키와_조회_시작일을_넣는다():
    urlopen = FakeUrlopen(api_response([api_item()]))

    items = collector.fetch_items("test-key", "20261120", urlopen)

    assert len(items) == 1
    query = urllib.parse.parse_qs(urllib.parse.urlparse(urlopen.urls[0]).query)
    assert query["serviceKey"] == ["test-key"]
    assert query["crtDt"] == ["20261120"]
    assert query["returnType"] == ["json"]


def test_한_쪽에_다_안_들어오면_다음_쪽을_가져온다(monkeypatch):
    monkeypatch.setattr(collector, "NUM_OF_ROWS", 2)
    urlopen = FakeUrlopen(
        api_response([api_item(1), api_item(2)], total_count=3),
        api_response([api_item(3)], total_count=3),
    )

    items = collector.fetch_items("k", "20261120", urlopen)

    assert [i["SN"] for i in items] == [1, 2, 3]
    assert len(urlopen.urls) == 2


def test_HTTP_오류_메시지에_서비스키가_들어가지_않는다():
    def urlopen(url, timeout):
        raise urllib.error.HTTPError(url, 500, "Internal Server Error", None, None)

    with pytest.raises(DisasterApiError) as error:
        collector.fetch_items("secret-key", "20261120", urlopen)

    assert "secret-key" not in str(error.value)
    assert error.value.__cause__ is None
    assert error.value.__suppress_context__


def test_응답이_JSON이_아니면_예외를_던진다():
    def urlopen(url, timeout):
        return io.BytesIO(b"<html>error</html>")

    with pytest.raises(DisasterApiError):
        collector.fetch_items("k", "20261120", urlopen)


# --- 메시지 변환 ---

def test_API_필드를_DisasterMessage_필드로_바꾼다():
    message = collector.to_message(api_item())

    assert message == {
        "serialNumber": "218001",
        "message": "[행정안전부] 대구 북구 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.",
        "regionName": "대구광역시 북구",
        "emergencyStep": "긴급재난",
        "disasterType": "지진",
        "issuedAt": "2026-11-20T10:15:00+09:00",
    }


@pytest.mark.parametrize("crt_dt", ["2026/11/20 10:15:00", "2026-11-20 10:15:00", "2026/11/20 10:15:00.0"])
def test_생성일시는_한국_시간으로_읽는다(crt_dt):
    message = collector.to_message(api_item(crt_dt=crt_dt))

    assert message["issuedAt"] == "2026-11-20T10:15:00+09:00"


@pytest.mark.parametrize("field", ["SN", "MSG_CN", "RCPTN_RGN_NM", "EMRG_STEP_NM", "CRT_DT"])
def test_필수값이_없으면_건너뛴다(field):
    item = api_item()
    item[field] = " " if field != "SN" else None

    assert collector.to_message(item) is None


# 1년치 조회에서 DST_SE_NM이 null(DST_SE_ID "X")로 온 기상청 문자 두 종류
@pytest.mark.parametrize(("dst_se_nm", "msg_cn", "expected"), [
    (None, "[기상청] 대구 북구 50mm/h 이상 강한 비로 침수 등 우려. 위험지역 접근 금지", "호우"),
    ("", "[기상청] 대구 북구 5cm/h 이상 강한 눈. 외출 자제, 안전에 유의", "대설"),
    (None, "[기상청] 대구 북구 기상 특보 발효. 안전에 유의", "기타"),
])
def test_재난_종류가_비어_있으면_본문으로_추정한다(dst_se_nm, msg_cn, expected):
    message = collector.to_message(api_item(DST_SE_NM=dst_se_nm, DST_SE_ID="X", MSG_CN=msg_cn))

    assert message["disasterType"] == expected
    assert message["message"] == msg_cn


def test_재난_종류가_있으면_본문과_상관없이_그대로_쓴다():
    message = collector.to_message(api_item(DST_SE_NM="지진", MSG_CN="50mm/h 이상 강한 비"))

    assert message["disasterType"] == "지진"


def test_생성일시_형식이_틀리면_건너뛴다():
    assert collector.to_message(api_item(crt_dt="20261120")) is None


# --- SQS 전송 ---

def test_문자마다_SQS_메시지_하나로_10개씩_묶어_보낸다():
    sqs = Mock()
    sqs.send_message_batch.return_value = {"Successful": [], "Failed": []}
    messages = [collector.to_message(api_item(sn)) for sn in range(23)]

    sent = collector.send_messages(sqs, "https://sqs.example/queue", messages)

    assert sent == 23
    calls = sqs.send_message_batch.call_args_list
    assert [len(c.kwargs["Entries"]) for c in calls] == [10, 10, 3]
    assert all(c.kwargs["QueueUrl"] == "https://sqs.example/queue" for c in calls)
    first = calls[0].kwargs["Entries"][0]
    assert json.loads(first["MessageBody"]) == messages[0]
    assert "지진" in first["MessageBody"]  # 한글을 \\u 로 바꾸지 않는다


def test_보낼_문자가_없으면_SQS를_부르지_않는다():
    sqs = Mock()

    assert collector.send_messages(sqs, "q", []) == 0
    sqs.send_message_batch.assert_not_called()


def test_일부_전송에_실패하면_예외를_던진다():
    sqs = Mock()
    sqs.send_message_batch.return_value = {"Successful": [{"Id": "0"}], "Failed": [{"Id": "1", "Code": "x"}]}
    messages = [collector.to_message(api_item(1)), collector.to_message(api_item(2))]

    with pytest.raises(RuntimeError, match="serialNumbers=\\['2'\\]"):
        collector.send_messages(sqs, "q", messages)


# --- 전체 흐름 ---

def test_조회_기간보다_오래된_문자는_보내지_않는다():
    now = datetime(2026, 11, 20, 11, 0, tzinfo=KST)
    urlopen = FakeUrlopen(api_response([
        api_item(1, crt_dt="2026/11/20 10:30:00"),
        api_item(2, crt_dt="2026/11/20 09:30:00"),
        api_item(3, crt_dt="잘못된 값"),
    ]))
    sqs = Mock()
    sqs.send_message_batch.return_value = {"Failed": []}

    result = collector.collect("k", "q", now, 60, urlopen, sqs)

    assert result == {"fetched": 3, "sent": 1}
    entries = sqs.send_message_batch.call_args.kwargs["Entries"]
    assert [json.loads(e["MessageBody"])["serialNumber"] for e in entries] == ["1"]


def test_조회_시작일은_조회_기간의_시작_날짜다():
    now = datetime(2026, 11, 20, 0, 30, tzinfo=KST)
    urlopen = FakeUrlopen(api_response([]))

    collector.collect("k", "q", now, 60, urlopen, Mock())

    query = urllib.parse.parse_qs(urllib.parse.urlparse(urlopen.urls[0]).query)
    assert query["crtDt"] == ["20261119"]


def test_환경변수가_없으면_실행하지_않는다(monkeypatch):
    monkeypatch.delenv("SOURCE", raising=False)
    monkeypatch.delenv("SAFETYDATA_SERVICE_KEY", raising=False)
    monkeypatch.setenv("DISASTER_SQS_QUEUE_URL", "q")

    with pytest.raises(RuntimeError, match="SAFETYDATA_SERVICE_KEY"):
        collector.lambda_handler({}, None)


def test_조회_쪽수_상한을_바꿀_수_있다(monkeypatch):
    monkeypatch.setattr(collector, "NUM_OF_ROWS", 1)
    urlopen = FakeUrlopen(
        api_response([api_item(1)], total_count=3),
        api_response([api_item(2)], total_count=3),
        api_response([api_item(3)], total_count=3),
    )

    items = collector.fetch_items("k", "20261120", urlopen, max_pages=2)

    assert [i["SN"] for i in items] == [1, 2]
    assert len(urlopen.urls) == 2
