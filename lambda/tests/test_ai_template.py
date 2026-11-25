import pytest

from test_collector_template import load_template


@pytest.fixture(scope="module")
def ai_template():
    return load_template("ai")


def resources(template):
    return template["Resources"]


def test_Knowledge_Base는_관리형이고_임베딩도_관리형이다(ai_template):
    # 벡터 저장소가 있는 종류는 계정의 임베딩 할당량(0) 때문에 동기화가 실패한다. (docs ADR 0011)
    props = resources(ai_template)["KnowledgeBase"]["Properties"]

    assert props["KnowledgeBaseConfiguration"] == {
        "Type": "MANAGED",
        "ManagedKnowledgeBaseConfiguration": {"EmbeddingModelType": "MANAGED"},
    }
    assert "StorageConfiguration" not in props


def test_데이터_소스는_문서_버킷을_관리형_커넥터로_읽는다(ai_template):
    config = resources(ai_template)["DocsDataSource"]["Properties"]["DataSourceConfiguration"]
    params = config["ManagedKnowledgeBaseConnectorConfiguration"]["ConnectorParameters"]

    assert config["Type"] == "MANAGED_KNOWLEDGE_BASE_CONNECTOR"
    assert params["type"] == "S3"
    assert params["connectionConfiguration"]["bucketName"] == {"Ref": "DocsBucket"}
    assert params["connectionConfiguration"]["bucketArn"] == {"Fn::GetAtt": ["DocsBucket", "Arn"]}


def test_데이터_소스는_미디어_추출을_끄고_파일_크기_제한이_허용_범위다(ai_template):
    # 미디어 추출을 끄면 maxFileSizeInMegaBytes는 1~500이어야 한다. 콘솔 기본값 10240이면 데이터 소스 생성이 400으로 실패한다.
    config = resources(ai_template)["DocsDataSource"]["Properties"]["DataSourceConfiguration"]
    connector = config["ManagedKnowledgeBaseConnectorConfiguration"]
    media = connector["MediaExtractionConfiguration"]

    assert 1 <= int(connector["ConnectorParameters"]["filterConfiguration"]["maxFileSizeInMegaBytes"]) <= 500
    assert media["ImageExtractionConfiguration"]["ImageExtractionStatus"] == "DISABLED"
    assert media["AudioExtractionConfiguration"]["AudioExtractionStatus"] == "DISABLED"
    assert media["VideoExtractionConfiguration"]["VideoExtractionStatus"] == "DISABLED"
    assert connector["DeletionProtectionConfiguration"]["DeletionProtectionStatus"] == "DISABLED"


def test_KB_역할은_이_계정_KB만_맡고_문서_버킷만_읽는다(ai_template):
    props = resources(ai_template)["KnowledgeBaseRole"]["Properties"]
    (trust,) = props["AssumeRolePolicyDocument"]["Statement"]
    (policy,) = props["Policies"]
    statements = {s["Sid"]: s for s in policy["PolicyDocument"]["Statement"]}

    assert trust["Principal"] == {"Service": "bedrock.amazonaws.com"}
    assert trust["Condition"]["StringEquals"] == {"aws:SourceAccount": {"Ref": "AWS::AccountId"}}
    assert statements["ListDocsBucket"]["Action"] == "s3:ListBucket"
    assert statements["ListDocsBucket"]["Resource"] == {"Fn::GetAtt": ["DocsBucket", "Arn"]}
    assert statements["ReadDocs"]["Action"] == "s3:GetObject"
    assert statements["ReadDocs"]["Resource"] == {"Fn::Sub": "${DocsBucket.Arn}/*"}
    assert set(statements) == {"ListDocsBucket", "ReadDocs", "PutKnowledgeBaseMetrics"}


def test_앱_서버는_이_KB의_Retrieve만_할_수_있다(ai_template):
    props = resources(ai_template)["AppKnowledgeBaseAccessPolicy"]["Properties"]
    (statement,) = props["PolicyDocument"]["Statement"]

    assert props["RoleName"] == {"Fn::ImportValue": {"Fn::Sub": "${AppStackName}-AppRoleName"}}
    assert statement["Action"] == "bedrock:Retrieve"
    assert statement["Resource"] == {"Fn::GetAtt": ["KnowledgeBase", "KnowledgeBaseArn"]}


def test_KB_ID는_앱_서버_환경_변수로_넘어간다(ai_template):
    # deploy/run.sh가 /dodam/backend/<이름>을 환경 변수 <이름>으로 넘긴다.
    props = resources(ai_template)["KnowledgeBaseIdParameter"]["Properties"]

    assert props["Name"] == "/dodam/backend/KNOWLEDGE_BASE_ID"
    assert props["Value"] == {"Ref": "KnowledgeBase"}


def test_문서_버킷은_공개되지_않고_스택과_같이_지워진다(ai_template):
    bucket = resources(ai_template)["DocsBucket"]
    props = bucket["Properties"]

    assert bucket["DeletionPolicy"] == "Delete"
    assert bucket["UpdateReplacePolicy"] == "Delete"
    assert all(props["PublicAccessBlockConfiguration"].values())
    assert props["OwnershipControls"] == {"Rules": [{"ObjectOwnership": "BucketOwnerEnforced"}]}


def test_Outputs로_동기화와_설정에_쓸_값을_내보낸다(ai_template):
    assert set(ai_template["Outputs"]) >= {"KnowledgeBaseId", "DataSourceId", "DocsBucketName"}
