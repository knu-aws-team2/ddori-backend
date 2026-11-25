import pytest

from test_collector_template import load_template


@pytest.fixture(scope="module")
def template():
    return load_template("reminder")


def resources(template):
    return template["Resources"]


def as_list(value):
    return value if isinstance(value, list) else [value]


def test_타이머_큐는_DLQ로_5번_뒤_넘긴다(template):
    queue = resources(template)["ReminderQueue"]["Properties"]
    dlq = resources(template)["ReminderDeadLetterQueue"]["Properties"]

    assert queue["QueueName"] == "dodam-reminder-timers"
    assert queue["VisibilityTimeout"] == 30
    assert queue["MessageRetentionPeriod"] == 86400
    assert queue["RedrivePolicy"]["maxReceiveCount"] == 5
    assert queue["RedrivePolicy"]["deadLetterTargetArn"] == {"Fn::GetAtt": ["ReminderDeadLetterQueue", "Arn"]}
    assert dlq["QueueName"] == "dodam-reminder-timers-dlq"
    assert dlq["MessageRetentionPeriod"] == 345600


def test_Scheduler_역할은_scheduler_서비스만_맡고_큐에_보내기만_한다(template):
    role = resources(template)["ReminderSchedulerRole"]["Properties"]
    (trust,) = role["AssumeRolePolicyDocument"]["Statement"]
    (policy,) = role["Policies"]
    (statement,) = policy["PolicyDocument"]["Statement"]

    assert trust["Principal"] == {"Service": "scheduler.amazonaws.com"}
    assert trust["Action"] == "sts:AssumeRole"
    assert trust["Condition"]["StringEquals"]["aws:SourceAccount"] == {"Ref": "AWS::AccountId"}
    assert statement["Effect"] == "Allow"
    assert statement["Action"] == "sqs:SendMessage"
    assert statement["Resource"] == {"Fn::GetAtt": ["ReminderQueue", "Arn"]}


def test_앱_정책은_일정_만들기_역할_넘기기_큐_받기만_한다(template):
    policy = resources(template)["AppReminderPolicy"]
    props = policy["Properties"]
    statements = props["PolicyDocument"]["Statement"]

    assert policy["Type"] == "AWS::IAM::RolePolicy"
    assert props["RoleName"] == {"Fn::ImportValue": {"Fn::Sub": "${AppStackName}-AppRoleName"}}
    assert all(s["Effect"] == "Allow" for s in statements)
    actions = {a for s in statements for a in as_list(s["Action"])}
    assert actions == {
        "scheduler:CreateSchedule",
        "iam:PassRole",
        "sqs:ReceiveMessage",
        "sqs:DeleteMessage",
        "sqs:ChangeMessageVisibility",
    }

    by_action = {a: s for s in statements for a in as_list(s["Action"])}
    schedule_arn = by_action["scheduler:CreateSchedule"]["Resource"]["Fn::Sub"]
    assert schedule_arn.endswith(":schedule/default/dodam-reminder-*")
    pass_role = by_action["iam:PassRole"]
    assert pass_role["Resource"] == {"Fn::GetAtt": ["ReminderSchedulerRole", "Arn"]}
    assert pass_role["Condition"] == {"StringEquals": {"iam:PassedToService": "scheduler.amazonaws.com"}}
    for action in ("sqs:ReceiveMessage", "sqs:DeleteMessage", "sqs:ChangeMessageVisibility"):
        assert by_action[action]["Resource"] == {"Fn::GetAtt": ["ReminderQueue", "Arn"]}


def test_출력에_서버_설정에_필요한_세_값이_있다(template):
    assert set(template["Outputs"]) == {"ReminderQueueUrl", "ReminderQueueArn", "ReminderSchedulerRoleArn"}
    assert template["Outputs"]["ReminderQueueUrl"]["Value"] == {"Ref": "ReminderQueue"}
    assert template["Outputs"]["ReminderQueueArn"]["Value"] == {"Fn::GetAtt": ["ReminderQueue", "Arn"]}
    assert template["Outputs"]["ReminderSchedulerRoleArn"]["Value"] == {"Fn::GetAtt": ["ReminderSchedulerRole", "Arn"]}
