#!/usr/bin/env python3
"""Build the bundled UI fonts for Memento.

Memento pairs two open-source (SIL OFL 1.1) typefaces:

* Instrument Serif  -> the Latin wordmark ("Memento")
* Noto Serif SC     -> editorial Chinese/Latin display type for greetings, dates and titles

The full Noto Serif SC variable font is ~25 MB, far too heavy for a notes app. This script
instantiates the weights we use (400 / 500 / 600) and subsets them to the characters that
actually appear in ``res/values/strings.xml`` plus a safety set of ASCII and punctuation.
Body copy stays on the system sans-serif family (Noto Sans CJK on Android), which needs no
font asset and keeps dynamic user content fully covered.

The script is deterministic and can be re-run whenever UI strings change:

    python scripts/build_fonts.py

Source files are cached under ``.scratch/fonts`` (git-ignored). Licenses are copied into
``app/src/main/assets/licenses/`` and must ship with the app.
"""

from __future__ import annotations

import shutil
import sys
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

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
    "noto": {
        "urls": with_mirrors("notoserifsc/NotoSerifSC%5Bwght%5D.ttf"),
        "license_urls": with_mirrors("notoserifsc/OFL.txt"),
        "font_name": "NotoSerifSC-VF.ttf",
        "license_name": "NotoSerifSC-OFL.txt",
        "min_font_size": 20_000_000,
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


def build_noto(text: str) -> None:
    source = CACHE / SOURCES["noto"]["font_name"]
    download(SOURCES["noto"]["urls"], source, min_size=SOURCES["noto"]["min_font_size"])
    targets = {
        "regular": 400,
        "medium": 500,
        "semibold": 600,
    }
    for suffix, weight in targets.items():
        font = TTFont(source)
        font = instantiateVariableFont(font, {"wght": weight}, inplace=True, updateFontNames=True)
        font = subset_font(font, text)
        output = RES_FONT / f"noto_serif_sc_ui_{suffix}.ttf"
        font.save(output)
        print(f"wrote {output.relative_to(ROOT)} ({output.stat().st_size} bytes, wght={weight})")


def build_instrument(text: str) -> None:
    source = CACHE / SOURCES["instrument"]["font_name"]
    download(SOURCES["instrument"]["urls"], source, min_size=SOURCES["instrument"]["min_font_size"])
    font = subset_font(TTFont(source), text)
    output = RES_FONT / "instrument_serif_regular.ttf"
    font.save(output)
    print(f"wrote {output.relative_to(ROOT)} ({output.stat().st_size} bytes)")


def copy_licenses() -> None:
    ASSET_LICENSES.mkdir(parents=True, exist_ok=True)
    for key, info in SOURCES.items():
        destination = ASSET_LICENSES / info["license_name"]
        download(info["license_urls"], CACHE / info["license_name"])
        shutil.copyfile(CACHE / info["license_name"], destination)
        print(f"wrote {destination.relative_to(ROOT)}")


def main() -> int:
    RES_FONT.mkdir(parents=True, exist_ok=True)
    text = collect_text()
    build_noto(text)
    build_instrument(text)
    copy_licenses()
    return 0


if __name__ == "__main__":
    sys.exit(main())
