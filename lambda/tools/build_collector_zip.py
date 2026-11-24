"""수집 Lambda 배포용 zip을 만든다. 로컬에서 손으로 실행하는 스크립트다.

collector.py 한 파일만 zip 맨 위에 넣는다. 시각과 권한을 고정해서 코드가 같으면 zip 바이트도 같다.
그래서 aws cloudformation package가 같은 파일로 보고 다시 올리지 않는다.

실행(lambda/ 안에서):
    python -m tools.build_collector_zip [--source 경로] [--output 경로]
"""

import argparse
import sys
import zipfile
from pathlib import Path

LAMBDA_DIR = Path(__file__).resolve().parents[1]
DEFAULT_SOURCE = LAMBDA_DIR / "collector.py"
DEFAULT_OUTPUT = LAMBDA_DIR / "dist" / "collector.zip"

# zip은 1980년 이전 시각을 못 쓴다. 고정값이라 빌드할 때마다 같은 바이트가 나온다.
FIXED_TIMESTAMP = (1980, 1, 1, 0, 0, 0)
FILE_MODE = 0o644


def build_zip(source: Path, output: Path) -> Path:
    source = Path(source)
    output = Path(output)
    output.parent.mkdir(parents=True, exist_ok=True)

    info = zipfile.ZipInfo("collector.py", date_time=FIXED_TIMESTAMP)
    info.compress_type = zipfile.ZIP_DEFLATED
    # 만든 OS 기본값(Windows는 0)이면 zip 바이트가 달라진다. 유닉스(3)로 고정한다.
    info.create_system = 3
    info.external_attr = FILE_MODE << 16
    with zipfile.ZipFile(output, "w") as archive:
        archive.writestr(info, source.read_bytes())
    return output


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description="수집 Lambda 배포용 zip을 만든다.")
    parser.add_argument("--source", type=Path, default=DEFAULT_SOURCE)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT)
    args = parser.parse_args(argv)

    print(build_zip(args.source, args.output))
    return 0


if __name__ == "__main__":
    sys.exit(main())
