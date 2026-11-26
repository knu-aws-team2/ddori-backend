import inspect
from pathlib import Path

import pytest
import yaml

import collector
from tools import build_collector_zip

INFRA_DIR = Path(__file__).resolve().parents[2] / "infra"

COLLECTOR_ENV_NAMES = {
    "SOURCE",
    "DISASTER_SQS_QUEUE_URL",
    "REPLAY_S3_BUCKET",
    "REPLAY_S3_KEY",
    "REPLAY_COUNT",
    "SAFETYDATA_SERVICE_KEY",
    "LOOKBACK_MINUTES",
}


class CfnLoader(yaml.SafeLoader):
    """CloudFormation 단축 태그(!Ref 등)를 읽는 로더."""


def _construct_tag(loader, tag_suffix, node):
    # !Ref x -> {"Ref": x}, !Sub s -> {"Fn::Sub": s}. 태그 이름을 키로 쓴다.
    if isinstance(node, yaml.ScalarNode):
        value = loader.construct_scalar(node)
    elif isinstance(node, yaml.SequenceNode):
        value = loader.construct_sequence(node, deep=True)
    else:
        value = loader.construct_mapping(node, deep=True)
    key = "Ref" if tag_suffix == "Ref" else f"Fn::{tag_suffix}"
    # !GetAtt A.B 는 ["A", "B"]로 맞춘다. 목록 표기와 같은 모양이 된다.
    if tag_suffix == "GetAtt" and isinstance(value, str):
        value = value.split(".", 1)
    return {key: value}


CfnLoader.add_multi_constructor("!", _construct_tag)


def load_template(name):
    with open(INFRA_DIR / f"{name}.yaml", encoding="utf-8") as f:
        return yaml.load(f, Loader=CfnLoader)


@pytest.fixture(scope="module")
def collector_template():
    return load_template("collector")


@pytest.fixture(scope="module")
def artifacts_template():
    return load_template("artifacts")


def resources(template):
    return template["Resources"]


def function_props(template):
    return resources(template)["CollectorFunction"]["Properties"]


def role_statements(template, role_id):
    policies = resources(template)[role_id]["Properties"]["Policies"]
    assert len(policies) == 1
    return policies[0]["PolicyDocument"]["Statement"]


def as_list(value):
    return value if isinstance(value, list) else [value]


def all_strings(node):
    if isinstance(node, str):
        yield node
    elif isinstance(node, dict):
        for key, value in node.items():
            yield from all_strings(key)
            yield from all_strings(value)
    elif isinstance(node, list):
        for item in node:
            yield from all_strings(item)


def test_핸들러와_런타임이_collector와_맞다(collector_template):
    props = function_props(collector_template)

    assert props["Handler"] == "collector.lambda_handler"
    assert callable(collector.lambda_handler)
    assert props["Runtime"] == "python3.13"


def test_허용_환경변수_이름은_collector_소스에_실제로_있다():
    source = inspect.getsource(collector)

    for name in COLLECTOR_ENV_NAMES:
        assert f'"{name}"' in source, f"collector.py가 {name}을 읽지 않는다."


def test_환경변수는_collector가_읽는_이름이다(collector_template):
    variables = function_props(collector_template)["Environment"]["Variables"]

    assert set(variables) <= COLLECTOR_ENV_NAMES
    assert variables["SOURCE"] == "replay"
    assert variables["DISASTER_SQS_QUEUE_URL"] == {"Ref": "DisasterQueue"}
    assert variables["REPLAY_S3_BUCKET"] == {"Ref": "ReplayBucket"}


def test_샘플_키와_읽기_권한이_같은_객체를_가리킨다(collector_template):
    variables = function_props(collector_template)["Environment"]["Variables"]
    statements = role_statements(collector_template, "CollectorRole")
    get_object = next(s for s in statements if "s3:GetObject" in as_list(s["Action"]))

    assert variables["REPLAY_S3_KEY"] == collector.DEFAULT_REPLAY_S3_KEY
    assert get_object["Resource"] == {
        "Fn::Sub": "${ReplayBucket.Arn}/" + collector.DEFAULT_REPLAY_S3_KEY
    }


def test_Lambda_역할은_큐_전송과_샘플_읽기만_한다(collector_template):
    statements = role_statements(collector_template, "CollectorRole")
    actions = {action for s in statements for action in as_list(s["Action"])}
    send_message = next(s for s in statements if "sqs:SendMessage" in as_list(s["Action"]))

    assert actions == {"sqs:SendMessage", "s3:GetObject"}
    assert not any("*" in text for text in all_strings(statements))
    assert send_message["Resource"] == {"Fn::GetAtt": ["DisasterQueue", "Arn"]}


def test_앱_서버_역할은_재난문자_큐_받기와_지우기만_한다(collector_template):
    policy = resources(collector_template)["AppDisasterQueuePolicy"]
    props = policy["Properties"]
    statements = props["PolicyDocument"]["Statement"]

    assert policy["Type"] == "AWS::IAM::RolePolicy"
    assert props["RoleName"] == {"Fn::ImportValue": {"Fn::Sub": "${AppStackName}-AppRoleName"}}
    assert collector_template["Parameters"]["AppStackName"]["Default"] == "dodam-app"
    assert all(s["Effect"] == "Allow" for s in statements)
    # SqsDisasterMessagePoller 가 부르는 API만 준다.
    assert {a for s in statements for a in as_list(s["Action"])} == {"sqs:ReceiveMessage", "sqs:DeleteMessage"}
    assert all(s["Resource"] == {"Fn::GetAtt": ["DisasterQueue", "Arn"]} for s in statements)


def test_Scheduler_역할은_이_함수_호출만_한다(collector_template):
    statements = role_statements(collector_template, "SchedulerRole")

    assert len(statements) == 1
    assert as_list(statements[0]["Action"]) == ["lambda:InvokeFunction"]
    assert statements[0]["Resource"] == {"Fn::GetAtt": ["CollectorFunction", "Arn"]}


def test_일정은_기본으로_꺼져_있다(collector_template):
    parameters = collector_template["Parameters"]
    schedule = resources(collector_template)["CollectorSchedule"]["Properties"]

    assert parameters["ScheduleState"]["Default"] == "DISABLED"
    assert parameters["ScheduleState"]["AllowedValues"] == ["ENABLED", "DISABLED"]
    assert parameters["ScheduleExpression"]["Default"] == "rate(30 minutes)"
    assert schedule["State"] == {"Ref": "ScheduleState"}


@pytest.mark.parametrize(
    "template_name, bucket_id",
    [("collector", "ReplayBucket"), ("artifacts", "ArtifactBucket")],
)
def test_버킷은_공개되지_않고_암호화된다(template_name, bucket_id):
    bucket = resources(load_template(template_name))[bucket_id]["Properties"]
    block = bucket["PublicAccessBlockConfiguration"]
    rule = bucket["BucketEncryption"]["ServerSideEncryptionConfiguration"][0]

    assert block == {
        "BlockPublicAcls": True,
        "BlockPublicPolicy": True,
        "IgnorePublicAcls": True,
        "RestrictPublicBuckets": True,
    }
    assert rule["ServerSideEncryptionByDefault"]["SSEAlgorithm"] == "AES256"


def test_큐는_한_시간만_보관한다(collector_template):
    queue = resources(collector_template)["DisasterQueue"]["Properties"]

    assert queue["MessageRetentionPeriod"] == 3600
    assert queue["QueueName"] == "dodam-disaster-messages"


def test_Outputs로_연결값을_내보낸다(collector_template, artifacts_template):
    assert set(collector_template["Outputs"]) >= {
        "DisasterQueueUrl",
        "DisasterQueueArn",
        "ReplayBucketName",
        "CollectorFunctionName",
    }
    assert set(artifacts_template["Outputs"]) >= {"ArtifactBucketName"}


@pytest.mark.parametrize("output_id", ["DisasterQueueUrl", "DisasterQueueArn"])
def test_큐_주소와_ARN은_다른_스택이_가져갈_수_있게_Export한다(collector_template, output_id):
    # 다른 스택이 !ImportValue dodam-collector-<이름> 으로 가져갈 수 있게 남겨 둔다. 앱 서버 큐 권한은 이 스택이 붙인다.
    export = collector_template["Outputs"][output_id]["Export"]

    assert export == {"Name": {"Fn::Sub": f"${{AWS::StackName}}-{output_id}"}}


TEMPLATE_PATHS = sorted(
    path for path in INFRA_DIR.glob("*.yaml") if not path.name.endswith(".packaged.yaml")
)


@pytest.mark.parametrize("path", TEMPLATE_PATHS, ids=lambda path: path.name)
def test_템플릿_값은_영어만_쓴다(path):
    # Description, 리소스 이름, 태그 값의 한국어는 AWS에 ?로 저장된다. # 주석은 읽을 때 빠지므로 한국어를 써도 된다.
    with open(path, encoding="utf-8") as f:
        template = yaml.load(f, Loader=CfnLoader)

    assert all(text.isascii() for text in all_strings(template))


def test_Lambda_코드는_빌드한_zip_파일을_가리킨다(collector_template):
    code = function_props(collector_template)["Code"]

    assert code == "../lambda/dist/collector.zip"
    assert (INFRA_DIR / code).resolve() == build_collector_zip.DEFAULT_OUTPUT.resolve()


def test_함수_설정이_정해진_값이다(collector_template):
    function = resources(collector_template)["CollectorFunction"]
    props = function["Properties"]
    role = resources(collector_template)["CollectorRole"]["Properties"]

    assert props["FunctionName"] == "dodam-collector"
    assert props["Timeout"] == 30
    assert props["MemorySize"] == 128
    assert function["DependsOn"] == "CollectorLogGroup"
    assert any(
        arn == {"Fn::Sub": "arn:${AWS::Partition}:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"}
        for arn in role["ManagedPolicyArns"]
    )


def test_로그_그룹은_이름이_정해지고_7일_보관한다(collector_template):
    props = resources(collector_template)["CollectorLogGroup"]["Properties"]

    assert props["LogGroupName"] == "/aws/lambda/dodam-collector"
    assert props["RetentionInDays"] == 7


def test_큐는_30초_가시성과_서버측_암호화를_쓴다(collector_template):
    props = resources(collector_template)["DisasterQueue"]["Properties"]

    assert props["VisibilityTimeout"] == 30
    assert props["SqsManagedSseEnabled"] is True


def test_일정은_재시도_없이_함수를_부른다(collector_template):
    props = resources(collector_template)["CollectorSchedule"]["Properties"]
    target = props["Target"]

    assert props["FlexibleTimeWindow"] == {"Mode": "OFF"}
    assert target["Arn"] == {"Fn::GetAtt": ["CollectorFunction", "Arn"]}
    assert target["RoleArn"] == {"Fn::GetAtt": ["SchedulerRole", "Arn"]}
    assert target["Input"] == "{}"
    assert target["RetryPolicy"] == {"MaximumRetryAttempts": 0, "MaximumEventAgeInSeconds": 60}


def test_역할은_정해진_서비스만_맡을_수_있다(collector_template):
    lambda_trust = resources(collector_template)["CollectorRole"]["Properties"]["AssumeRolePolicyDocument"]
    scheduler_trust = resources(collector_template)["SchedulerRole"]["Properties"]["AssumeRolePolicyDocument"]
    scheduler_statement = scheduler_trust["Statement"][0]

    assert lambda_trust["Statement"][0]["Principal"] == {"Service": "lambda.amazonaws.com"}
    assert scheduler_statement["Principal"] == {"Service": "scheduler.amazonaws.com"}
    assert scheduler_statement["Condition"] == {
        "StringEquals": {"aws:SourceAccount": {"Ref": "AWS::AccountId"}}
    }


@pytest.mark.parametrize(
    "template_name, resource_id",
    [
        ("collector", "ReplayBucket"),
        ("artifacts", "ArtifactBucket"),
        ("collector", "DisasterQueue"),
    ],
)
def test_스택을_지우면_버킷과_큐도_같이_지워진다(template_name, resource_id):
    resource = resources(load_template(template_name))[resource_id]

    assert resource["DeletionPolicy"] == "Delete"
    if resource["Type"] == "AWS::S3::Bucket":
        assert resource["UpdateReplacePolicy"] == "Delete"
        assert resource["Properties"]["OwnershipControls"] == {
            "Rules": [{"ObjectOwnership": "BucketOwnerEnforced"}]
        }
