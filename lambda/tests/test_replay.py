import io
import json
from datetime import datetime, timedelta, timezone
from pathlib import Path
from unittest.mock import Mock

import pytest

import collector
from collector import KST, replay, replay_serial_number, to_message, to_replay_message, load_samples, pick_samples
from tools.make_replay_samples import CARD_TYPES, DEMO_REGION, EXTRA_TYPES, receives

NOW = datetime(2026, 11, 24, 10, 15, 30, 123456, tzinfo=KST)


def sample_item(sn=218001, **overrides):
    item = {
        "SN": sn,
        "MSG_CN": "[행정안전부] 대구 북구 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.",
        "RCPTN_RGN_NM": "대구광역시 북구",
        "EMRG_STEP_NM": "긴급재난",
        "DST_SE_NM": "지진",
        "CRT_DT": "2026/11/20 10:15:00",
        "REG_YMD": "2026/11/20 10:25:00",
    }
    item.update(overrides)
    return item


class FakeS3:
    def __init__(self, body):
        self.body, self.calls = body, []

    def get_object(self, Bucket, Key):
        self.calls.append((Bucket, Key))
        return {"Body": io.BytesIO(self.body.encode("utf-8"))}


def fake_sqs():
    sqs = Mock()
    sqs.send_message_batch.return_value = {"Successful": [], "Failed": []}
    return sqs


def test_일련번호는_REPLAY_원본번호_실행분이다():
    assert replay_serial_number(218001, NOW) == "REPLAY-218001-202611241015"


def test_같은_분이면_같은_일련번호_다른_분이면_다른_일련번호다():
    assert replay_serial_number(1, NOW) == replay_serial_number(1, NOW + timedelta(seconds=20))
    assert replay_serial_number(1, NOW) != replay_serial_number(1, NOW + timedelta(minutes=1))


def test_UTC_시각도_한국_시간으로_바꾼다():
    now = datetime(2026, 11, 24, 1, 15, 30, tzinfo=timezone.utc)

    assert replay_serial_number(218001, now).endswith("202611241015")
    assert to_replay_message(sample_item(), now)["issuedAt"] == "2026-11-24T10:15:30+09:00"


def test_재생_메시지는_일련번호와_발송시각만_다르다():
    item = sample_item()
    expected = to_message(item)
    actual = to_replay_message(item, NOW)

    assert actual["serialNumber"] == "REPLAY-218001-202611241015"
    assert actual["issuedAt"] == "2026-11-24T10:15:30+09:00"
    assert set(actual) == set(expected)
    for key in expected:
        if key not in ("serialNumber", "issuedAt"):
            assert actual[key] == expected[key]


def test_일련번호가_50자를_넘으면_건너뛴다():
    assert to_replay_message(sample_item(sn="9" * 31), NOW) is None
    message = to_replay_message(sample_item(sn="9" * 30), NOW)
    assert len(message["serialNumber"]) == 50


def test_필수값이_없는_샘플은_건너뛴다():
    assert to_replay_message(sample_item(MSG_CN=None), NOW) is None


def test_재난_종류가_빈_샘플은_본문으로_추정한다():
    item = sample_item(DST_SE_NM=None, MSG_CN="[기상청] 50mm/h 이상 강한 비가 내리고 있습니다.")

    assert to_replay_message(item, NOW)["disasterType"] == "호우"


def test_S3에서_샘플_배열을_읽는다():
    item = sample_item()
    s3 = FakeS3(json.dumps([item], ensure_ascii=False))

    assert load_samples(s3, "b", "k") == [item]
    assert s3.calls == [("b", "k")]


def test_S3_샘플이_배열이_아니면_예외를_던진다():
    with pytest.raises(ValueError):
        load_samples(FakeS3("{}"), "b", "k")


def test_같은_시각이면_같은_샘플을_고른다():
    items = list(range(10))

    assert pick_samples(items, NOW, 3) == pick_samples(items, NOW, 3)


def test_고른_샘플은_서로_다르고_모두_샘플_안에_있다():
    items = list(range(10))
    picked = pick_samples(items, NOW, 3)

    assert len(set(picked)) == 3
    assert set(picked) <= set(items)


def test_개수가_샘플보다_많으면_샘플_수만큼_보낸다():
    items = [sample_item(1), sample_item(2)]

    assert len(pick_samples(items, NOW, 5)) == 2
    assert replay("q", NOW, items, 5, fake_sqs())["sent"] == 2


def test_시각이_바뀌면_다른_샘플도_나온다():
    items = list(range(10))
    results = {tuple(pick_samples(items, NOW + timedelta(minutes=m), 1)) for m in range(60)}

    assert len(results) >= 2


def test_재생하면_SQS에_실제_수집과_같은_형식으로_보낸다():
    item = sample_item()
    sqs = fake_sqs()

    assert replay("q", NOW, [item], 1, sqs) == {"samples": 1, "sent": 1}

    body = sqs.send_message_batch.call_args.kwargs["Entries"][0]["MessageBody"]
    assert set(json.loads(body)) == set(to_message(item))
    assert "\\u" not in body
    assert "지진" in body
    assert json.loads(body)["serialNumber"].startswith("REPLAY-")


def test_유효한_샘플이_없으면_예외를_던진다():
    sqs = fake_sqs()

    with pytest.raises(RuntimeError):
        replay("q", NOW, [], 1, sqs)
    with pytest.raises(RuntimeError):
        replay("q", NOW, [sample_item(MSG_CN=None)], 1, sqs)
    sqs.send_message_batch.assert_not_called()


def setup_handler(monkeypatch, samples, **env):
    for name in ("SOURCE", "SAFETYDATA_SERVICE_KEY", "REPLAY_S3_BUCKET", "REPLAY_S3_KEY", "REPLAY_COUNT"):
        monkeypatch.delenv(name, raising=False)
    monkeypatch.setenv("DISASTER_SQS_QUEUE_URL", "q")
    for name, value in env.items():
        monkeypatch.setenv(name, value)
    s3, sqs = FakeS3(json.dumps(samples, ensure_ascii=False)), fake_sqs()
    monkeypatch.setattr(collector, "_get_s3_client", lambda: s3)
    monkeypatch.setattr(collector, "_get_sqs_client", lambda: sqs)
    return s3, sqs


def test_재생_모드는_서비스키_없이_S3_샘플을_보낸다(monkeypatch):
    s3, sqs = setup_handler(monkeypatch, [sample_item()], SOURCE="replay", REPLAY_S3_BUCKET="b")

    assert collector.lambda_handler({}, None) == {"samples": 1, "sent": 1}
    assert s3.calls == [("b", "replay/disaster-messages.json")]


def test_REPLAY_S3_KEY와_REPLAY_COUNT를_바꿀_수_있다(monkeypatch):
    samples = [sample_item(1), sample_item(2), sample_item(3)]
    s3, sqs = setup_handler(monkeypatch, samples, SOURCE="replay", REPLAY_S3_BUCKET="b",
                            REPLAY_S3_KEY="x.json", REPLAY_COUNT="2")

    assert collector.lambda_handler({}, None)["sent"] == 2
    assert s3.calls == [("b", "x.json")]


def test_재생_모드에_버킷이_없으면_실행하지_않는다(monkeypatch):
    setup_handler(monkeypatch, [sample_item()], SOURCE="replay")

    with pytest.raises(RuntimeError, match="REPLAY_S3_BUCKET"):
        collector.lambda_handler({}, None)


@pytest.mark.parametrize("count", ["0", "abc"])
def test_REPLAY_COUNT가_양수가_아니면_실행하지_않는다(monkeypatch, count):
    setup_handler(monkeypatch, [sample_item()], SOURCE="replay", REPLAY_S3_BUCKET="b", REPLAY_COUNT=count)

    with pytest.raises(RuntimeError, match="REPLAY_COUNT"):
        collector.lambda_handler({}, None)


def test_SOURCE가_알_수_없는_값이면_실행하지_않는다(monkeypatch):
    setup_handler(monkeypatch, [sample_item()], SOURCE="foo")

    with pytest.raises(RuntimeError, match="SOURCE"):
        collector.lambda_handler({}, None)


def test_SOURCE가_없으면_API_모드다(monkeypatch):
    setup_handler(monkeypatch, [sample_item()])

    with pytest.raises(RuntimeError, match="SAFETYDATA_SERVICE_KEY"):
        collector.lambda_handler({}, None)


# --- 레포 샘플 파일 ---

SAMPLE_FILE = Path(__file__).resolve().parents[2] / "data" / "disaster-messages" / "replay-samples.json"


def test_레포_샘플은_모두_재생할_수_있다():
    items = json.loads(SAMPLE_FILE.read_text(encoding="utf-8"))

    assert isinstance(items, list)
    assert 20 <= len(items) <= 40
    messages = [to_replay_message(item, NOW) for item in items]
    assert all(message is not None for message in messages)
    for item, message in zip(items, messages):
        assert str(item["SN"]).isdigit() and len(str(item["SN"])) <= 30
        assert message["disasterType"] in CARD_TYPES + EXTRA_TYPES
    assert len({" ".join(item["MSG_CN"].split()) for item in items}) == len(items)
    demo = [item for item in items if receives(item["RCPTN_RGN_NM"], DEMO_REGION)]
    assert len(demo) * 2 >= len(items)
