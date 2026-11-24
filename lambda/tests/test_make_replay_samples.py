import pytest

import collector
from tools.make_replay_samples import DEMO_REGION, KEEP_FIELDS, main, receives, select_samples


def item(sn, msg="[행정안전부] 지진 발생. 안전에 유의 바랍니다.", region="대구광역시 북구", step="긴급재난",
         dst="지진", crt_dt="2026/11/20 10:15:00", **extra):
    data = {
        "SN": sn,
        "MSG_CN": msg,
        "RCPTN_RGN_NM": region,
        "EMRG_STEP_NM": step,
        "DST_SE_NM": dst,
        "DST_SE_ID": "1",
        "CRT_DT": crt_dt,
        "REG_YMD": "2026/11/20 10:25:00",
    }
    data.update(extra)
    return data


def sns(items):
    return [i["SN"] for i in items]


@pytest.mark.parametrize("region", [
    "대구광역시 북구",
    "대구광역시 전체",
    "대구광역시",
    "경상북도 포항시, 대구광역시 북구 산격동",
])
def test_수신_지역에_대구_북구나_대구_전체가_있으면_받는다(region):
    assert receives(region, DEMO_REGION)


@pytest.mark.parametrize("region", ["부산광역시 북구", "대구광역시 동구"])
def test_수신_지역이_다르면_받지_않는다(region):
    assert not receives(region, DEMO_REGION)


def test_훈련과_TEST와_기타는_고르지_않는다():
    items = [
        item(1, msg="훈련 상황입니다."),
        item(2, msg="TEST ALERT"),
        item(3, dst="기타"),
        item(4, step="위급재난"),
        item(5, msg="정상 지진 문자"),
    ]

    assert sns(select_samples(items)) == [5]


def test_해제_안내는_고르지_않는다():
    items = [
        item(1, msg="오늘 18:00부로 산사태주의보가 해제되었음을 알려드립니다.", dst="산사태"),
        item(2, msg="산사태 위험이 높으니 산림 인접지역 출입을 자제하세요.", dst="산사태"),
    ]

    assert sns(select_samples(items)) == [2]


def test_태풍은_본문에_태풍이_있어야_고른다():
    items = [
        item(1, msg="날씨가 매우 춥고 결빙우려가 있으니 차량 운행에 주의하세요.", dst="태풍"),
        item(2, msg="태풍 영향으로 강한 비와 바람이 예상됩니다.", dst="태풍"),
    ]

    assert sns(select_samples(items)) == [2]


def test_본문이_같은_문자는_하나만_고른다():
    items = [item(1, msg="같은  본문"), item(2, msg="같은 본문", crt_dt="2026/11/21 10:00:00")]

    assert len(select_samples(items)) == 1


def test_대구_북구가_받는_문자를_먼저_고른다():
    items = [item(i, msg=f"북구 {i}", crt_dt=f"2026/11/{i:02d} 10:00:00") for i in (1, 2)]
    items += [item(i, msg=f"타지역 {i}", region="부산광역시", crt_dt=f"2026/11/{i:02d} 10:00:00") for i in (10, 11, 12)]

    selected = select_samples(items, per_card_type=2, untyped_heavy_rain=0, per_extra_type=0)

    assert sorted(sns(selected)) == [1, 2]


def test_종류마다_정한_개수까지만_고른다():
    items = [item(i, msg=f"지진 {i}") for i in range(1, 7)]
    items += [item(10 + i, msg=f"{i}0mm/h 이상 강한 비", dst=None) for i in range(1, 4)]
    items += [item(20 + i, msg=f"한파 {i}", dst="한파") for i in range(1, 4)]

    selected = select_samples(items)

    assert len([i for i in selected if i["DST_SE_NM"] == "지진"]) == 4
    assert len([i for i in selected if i["SN"] in (11, 12, 13)]) == 2
    assert len([i for i in selected if i["DST_SE_NM"] == "한파"]) == 2


def test_필요한_필드만_남기고_생성일시순으로_정렬한다():
    items = [
        item(1, msg="나중", crt_dt="2026/11/22 10:00:00"),
        item(2, msg="먼저", crt_dt="2026/11/20 10:00:00"),
    ]

    selected = select_samples(items)

    assert sns(selected) == [2, 1]
    assert "REG_YMD" not in selected[0]
    assert set(selected[0]) <= set(KEEP_FIELDS)


def test_고른_샘플이_없으면_파일을_쓰지_않는다(tmp_path, monkeypatch):
    monkeypatch.setenv("SAFETYDATA_SERVICE_KEY", "dummy-key")
    monkeypatch.setattr(collector, "fetch_items", lambda *args, **kwargs: [])
    out = tmp_path / "out.json"

    assert main(["--out", str(out)]) == 1
    assert not out.exists()


def test_조회_쪽수는_1_이상이어야_한다(tmp_path):
    with pytest.raises(SystemExit):
        main(["--max-pages", "0", "--out", str(tmp_path / "o.json")])
