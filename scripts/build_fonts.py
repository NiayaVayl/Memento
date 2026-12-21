#!/usr/bin/env python3
"""Build Memento's handwritten Chinese type and the archival Instrument Serif subset.

Run python scripts/build_fonts.py after editing strings.xml. Xiaolai covers
static labels, while Yozai ships unmodified for notes and transcriptions.
The Kevin Sans wordmark files are already provided separately.
"""

from __future__ import annotations

import hashlib
import shutil
import sys
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / ".scratch" / "fonts"
RES_FONT = ROOT / "app" / "src" / "main" / "res" / "font"
ASSET_LICENSES = ROOT / "app" / "src" / "main" / "assets" / "licenses"
STRINGS = ROOT / "app" / "src" / "main" / "res" / "values" / "strings.xml"

RAW = "https://raw.githubusercontent.com/google/fonts/main/ofl/"
MIRRORS = ("https://ghfast.top/", "https://gh-proxy.com/")


def with_mirrors(path: str) -> list[str]:
    canonical = RAW + path
    return [canonical] + [mirror + canonical for mirror in MIRRORS]


SOURCES = {
    "xiaolai": {
        "urls": ["https://github.com/lxgw/kose-font/releases/download/v3.126/Xiaolai-Regular.ttf"],
        "license_urls": ["https://raw.githubusercontent.com/lxgw/kose-font/v3.126/OFL.txt"],
        "font_name": "Xiaolai-Regular.ttf",
        "license_name": "Xiaolai-OFL.txt",
        "sha256": "e2f68daf0e72777a8cf58bc83de1b98634b251e537ddbfca24b0ae50d1802da2",
    },
    "yozai": {
        "urls": ["https://github.com/lxgw/yozai-font/releases/download/v0.868/Yozai-Medium.ttf"],
        "license_urls": ["https://raw.githubusercontent.com/lxgw/yozai-font/v0.868/OFL.txt"],
        "font_name": "Yozai-Medium.ttf",
        "license_name": "Yozai-OFL.txt",
        "sha256": "05f50f252b45197d0d6148a4abc3e37c7cd4cfdf03c955b57c25d53d924f835f",
    },
    "instrument": {
        "urls": with_mirrors("instrumentserif/InstrumentSerif-Regular.ttf"),
        "license_urls": with_mirrors("instrumentserif/OFL.txt"),
        "font_name": "InstrumentSerif-Regular.ttf",
        "license_name": "InstrumentSerif-OFL.txt",
        "min_font_size": 50_000,
    },
}

EXTRA_CHARS = (
    "，。？！：；、·—–…“”‘’（）《》「」『』【】"
    "•・"
    "0123456789"
    "abcdefghijklmnopqrstuvwxyz"
    "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    " !\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~"
)


def download(urls: list[str], destination: Path, min_size: int = 1024) -> None:
    if destination.exists() and destination.stat().st_size >= min_size:
        return
    if destination.exists():
        print(f"discard incomplete cache {destination.name}", flush=True)
        destination.unlink()
    destination.parent.mkdir(parents=True, exist_ok=True)
    errors: list[str] = []
    for url in urls:
        part = destination.with_suffix(destination.suffix + ".part")
        try:
            print(f"download {url}", flush=True)
            request = urllib.request.Request(url, headers={"User-Agent": "MementoFontBuilder/1.0"})
            with urllib.request.urlopen(request, timeout=30) as response, part.open("wb") as file:
                written = 0
                while True:
                    chunk = response.read(1024 * 512)
                    if not chunk:
                        break
                    file.write(chunk)
                    written += len(chunk)
                    if written % (4 * 1024 * 1024) < len(chunk):
                        print(f"  {written / 1_048_576:.1f} MiB", flush=True)
            if part.stat().st_size < min_size:
                raise OSError(f"incomplete response ({part.stat().st_size} bytes)")
            part.replace(destination)
            return
        except Exception as error:  # noqa: BLE001 - try the next mirror
            errors.append(f"{url}: {error}")
            if part.exists():
                part.unlink()
    raise RuntimeError("all download sources failed:\n" + "\n".join(errors))


def collect_text() -> str:
    tree = ET.parse(STRINGS)
    root = tree.getroot()
    characters = set(EXTRA_CHARS)
    for element in root.iter():
        if element.tag in {"string", "item"} and element.text:
            characters.update(element.text)
    text = "".join(sorted(characters))
    print(f"charset: {len(text)} characters")
    return text


def subset_font(font: TTFont, text: str) -> TTFont:
    options = subset.Options()
    # Keep shaping-critical features and the full name table (copyright/license notices).
    options.layout_features = ["*"]
    options.name_IDs = ["*"]
    options.name_legacy = True
    options.name_languages = ["*"]
    options.notdef_glyph = True
    options.notdef_outline = True
    options.recommended_glyphs = True
    subsetter = subset.Subsetter(options=options)
    subsetter.populate(text=text)
    subsetter.subset(font)
    return font


def build_handwriting(text: str) -> None:
    for key, name in (("xiaolai", "xiaolai_ui.ttf"), ("yozai", "yozai_medium.ttf")):
        info = SOURCES[key]
        source = CACHE / info["font_name"]
        download(info["urls"], source)
        if hashlib.sha256(source.read_bytes()).hexdigest() != info["sha256"]:
            raise ValueError(f"Unexpected font file: {source}")
        output = RES_FONT / name
        if key == "xiaolai":
            with TTFont(source, recalcTimestamp=False) as font:
                subset_font(font, text).save(output)
        else:
            shutil.copyfile(source, output)
        with TTFont(output) as font:
            cmap = font.getBestCmap()
            missing = [c for c in text if c.isprintable() and ord(c) not in cmap]
            if missing:
                raise ValueError(f"{name} is missing {missing}")
        print(f"wrote {output.relative_to(ROOT)} ({output.stat().st_size} bytes)")


def build_instrument(text: str) -> None:
    source = CACHE / SOURCES["instrument"]["font_name"]
    download(SOURCES["instrument"]["urls"], source, min_size=SOURCES["instrument"]["min_font_size"])
    font = subset_font(TTFont(source, recalcTimestamp=False), text)
    output = RES_FONT / "instrument_serif_regular.ttf"
    font.save(output)
    print(f"wrote {output.relative_to(ROOT)} ({output.stat().st_size} bytes)")


def copy_licenses() -> None:
    ASSET_LICENSES.mkdir(parents=True, exist_ok=True)
    seen = set()
    for key, info in SOURCES.items():
        name = info["license_name"]
        if name in seen:
            continue
        seen.add(name)
        destination = ASSET_LICENSES / name
        download(info["license_urls"], CACHE / name)
        shutil.copyfile(CACHE / name, destination)
        print(f"wrote {destination.relative_to(ROOT)}")


def main() -> int:
    RES_FONT.mkdir(parents=True, exist_ok=True)
    text = collect_text()
    build_handwriting(text)
    build_instrument(text)
    copy_licenses()
    return 0


if __name__ == "__main__":
    sys.exit(main())
