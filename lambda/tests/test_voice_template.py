import re

import pytest

from test_collector_template import INFRA_DIR, load_template


@pytest.fixture(scope="module")
def template():
    return load_template("voice")


def test_리소스는_앱_음성_정책_하나뿐이다(template):
    assert list(template["Resources"]) == ["AppVoicePolicy"]
    assert template["Resources"]["AppVoicePolicy"]["Type"] == "AWS::IAM::RolePolicy"


def test_앱_역할은_dodam_app_스택의_내보낸_값으로_찾는다(template):
    props = template["Resources"]["AppVoicePolicy"]["Properties"]

    assert template["Parameters"]["AppStackName"]["Default"] == "dodam-app"
    assert props["RoleName"] == {"Fn::ImportValue": {"Fn::Sub": "${AppStackName}-AppRoleName"}}
    assert props["PolicyName"] == "dodam-voice-access"


def test_권한은_음성_합성_하나만_허용한다(template):
    props = template["Resources"]["AppVoicePolicy"]["Properties"]
    (statement,) = props["PolicyDocument"]["Statement"]

    assert statement["Sid"] == "SynthesizeSpeech"
    assert statement["Effect"] == "Allow"
    assert statement["Action"] == "polly:SynthesizeSpeech"
    assert statement["Resource"] == "*"


def test_템플릿_글자는_영어만_쓴다():
    text = (INFRA_DIR / "voice.yaml").read_text(encoding="utf-8")

    assert not re.search(r"[\uac00-\ud7a3]", text)
