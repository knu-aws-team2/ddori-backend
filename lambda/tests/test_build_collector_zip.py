import os
import zipfile

from tools import build_collector_zip
from tools.build_collector_zip import build_zip


def test_zip에는_collector_파일_하나만_루트에_들어간다(tmp_path):
    source = tmp_path / "collector.py"
    source.write_bytes("print('안녕')\n".encode("utf-8"))

    output = build_zip(source, tmp_path / "out" / "collector.zip")

    with zipfile.ZipFile(output) as archive:
        assert archive.namelist() == ["collector.py"]
        assert archive.read("collector.py") == source.read_bytes()


def test_같은_파일로_두_번_만들면_zip_바이트가_같다(tmp_path):
    source = tmp_path / "collector.py"
    source.write_text("x = 1\n", encoding="utf-8")

    first = build_zip(source, tmp_path / "a.zip").read_bytes()
    # 파일 수정 시각이 달라도 zip 바이트는 같아야 한다.
    os.utime(source, (1_900_000_000, 1_900_000_000))
    second = build_zip(source, tmp_path / "b.zip").read_bytes()

    assert first == second


def test_출력_폴더가_없으면_만든다(tmp_path):
    source = tmp_path / "collector.py"
    source.write_text("x = 1\n", encoding="utf-8")
    output = tmp_path / "dist" / "nested" / "collector.zip"

    assert build_zip(source, output) == output
    assert output.is_file()


def test_main은_출력_경로를_찍고_0을_돌려준다(tmp_path, capsys):
    source = tmp_path / "collector.py"
    source.write_text("x = 1\n", encoding="utf-8")
    output = tmp_path / "collector.zip"

    code = build_collector_zip.main(["--source", str(source), "--output", str(output)])

    assert code == 0
    assert str(output) in capsys.readouterr().out


def test_zip을_만든_OS와_상관없이_create_system은_유닉스로_고정된다(tmp_path):
    source = tmp_path / "collector.py"
    source.write_text("x = 1\n", encoding="utf-8")

    output = build_zip(source, tmp_path / "collector.zip")

    with zipfile.ZipFile(output) as archive:
        assert archive.getinfo("collector.py").create_system == 3


def test_zip_안_파일_시각은_수정_시각과_상관없이_1980년으로_고정된다(tmp_path):
    source = tmp_path / "collector.py"
    source.write_text("x = 1\n", encoding="utf-8")
    os.utime(source, (1_900_000_000, 1_900_000_000))

    output = build_zip(source, tmp_path / "collector.zip")

    with zipfile.ZipFile(output) as archive:
        assert archive.getinfo("collector.py").date_time == (1980, 1, 1, 0, 0, 0)
