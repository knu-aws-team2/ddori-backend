import re
from pathlib import Path

import pytest
import yaml

from test_collector_template import all_strings, as_list, load_template

WORKFLOW_PATH = Path(__file__).resolve().parents[2] / ".github" / "workflows" / "deploy.yml"
SHA = "0123456789abcdef0123456789abcdef01234567"


@pytest.fixture(scope="module")
def deploy_template():
    return load_template("deploy")


@pytest.fixture(scope="module")
def workflow():
    with open(WORKFLOW_PATH, encoding="utf-8") as f:
        return yaml.safe_load(f)


def resources(template):
    return template["Resources"]


def deploy_role_statements(template):
    policies = resources(template)["GitHubDeployRole"]["Properties"]["Policies"]
    assert len(policies) == 1
    return policies[0]["PolicyDocument"]["Statement"]


def document_content(template):
    return resources(template)["DeployDocument"]["Properties"]["Content"]


def test_배포_역할은_ddori_backend_main_브랜치_토큰만_받는다(deploy_template):
    trust = resources(deploy_template)["GitHubDeployRole"]["Properties"]["AssumeRolePolicyDocument"]
    (statement,) = trust["Statement"]
    condition = statement["Condition"]["StringEquals"]

    assert statement["Action"] == "sts:AssumeRoleWithWebIdentity"
    assert condition["token.actions.githubusercontent.com:aud"] == "sts.amazonaws.com"
    assert condition["token.actions.githubusercontent.com:sub"] == {"Ref": "GitHubSubject"}
    assert (
        deploy_template["Parameters"]["GitHubSubject"]["Default"]
        == "repo:knu-aws-team2@356509190/ddori-backend@1461308328:ref:refs/heads/main"
    )


def test_배포_역할은_업로드와_배포_문서_실행과_결과_조회만_한다(deploy_template):
    statements = {s["Sid"]: s for s in deploy_role_statements(deploy_template)}

    assert set(statements) == {"UploadRelease", "RunDeployDocument", "ReadCommandResult"}
    assert statements["UploadRelease"]["Action"] == "s3:PutObject"
    assert statements["UploadRelease"]["Resource"] == {"Fn::Sub": "${DeployBucket.Arn}/releases/*"}
    assert not any("*" in text for text in all_strings(statements["RunDeployDocument"]))
    # 리소스를 제한할 수 없는 결과 조회만 전체(*)를 쓰고, 읽기 동작만 있다.
    assert statements["ReadCommandResult"]["Action"] == [
        "ssm:GetCommandInvocation",
        "ssm:ListCommandInvocations",
    ]


def test_SendCommand는_배포_문서와_앱_서버에만_쓸_수_있다(deploy_template):
    statement = next(
        s for s in deploy_role_statements(deploy_template) if "ssm:SendCommand" in as_list(s["Action"])
    )
    document_arn, instance_arn = statement["Resource"]

    assert document_arn["Fn::Sub"].endswith(":document/${DeployDocument}")
    assert instance_arn["Fn::Sub"][0].endswith(":instance/${InstanceId}")
    assert "AWS-RunShellScript" not in " ".join(all_strings(statement))


@pytest.mark.parametrize(
    "key, allowed",
    [
        (f"releases/{SHA}.tar.gz", True),
        (f"releases/{SHA[:12]}.tar.gz", False),
        (f"releases/{SHA}.tar.gz; reboot", False),
        (f"../releases/{SHA}.tar.gz", False),
        (f"releases/{SHA.upper()}.tar.gz", False),
    ],
)
def test_배포_문서는_커밋_SHA_형식의_배포_파일_경로만_받는다(deploy_template, key, allowed):
    pattern = document_content(deploy_template)["parameters"]["releaseKey"]["allowedPattern"]

    assert bool(re.fullmatch(pattern, key)) is allowed


def test_워크플로는_템플릿의_배포_문서_이름과_경로_형식을_쓴다(deploy_template, workflow):
    env = workflow["jobs"]["deploy"]["env"]
    run_steps = " ".join(step.get("run", "") for step in workflow["jobs"]["deploy"]["steps"])

    assert env["DEPLOY_DOCUMENT"] == resources(deploy_template)["DeployDocument"]["Properties"]["Name"]
    assert "releaseKey=releases/$SHA.tar.gz" in run_steps


def test_워크플로는_OIDC_토큰만_추가로_요청한다(workflow):
    assert workflow["permissions"] == {"contents": "read", "id-token": "write"}


def test_배포_스크립트가_찾는_파일을_워크플로가_묶는다(deploy_template, workflow):
    script = document_content(deploy_template)["mainSteps"][0]["inputs"]["runCommand"][0]["Fn::Sub"][0]
    run_steps = " ".join(step.get("run", "") for step in workflow["jobs"]["deploy"]["steps"])

    for name in ("app.jar", "run.sh"):
        assert f'test -f "$REL/{name}"' in script
    assert "tar -czf release.tar.gz -C release app.jar run.sh" in run_steps
