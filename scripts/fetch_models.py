#!/usr/bin/env python3
"""Download the offline ASR model files into .tools/models/ (git-ignored).

SenseVoice and Silero VAD are bundled by the app. Whisper is only used in benchmarks.
Usage (from repository root):

    python scripts/fetch_models.py                 # required files
    python scripts/fetch_models.py --with-whisper       # include Tiny/Base for comparisons
    python scripts/fetch_models.py --with-whisper-small # include all comparison models

Silero is fetched from GitHub. For Hugging Face files the default is hf-mirror.com; override via
HF_ENDPOINT=https://huggingface.co. SHA-256 values pin the exact revisions this report measured;
the script fails if a downloaded file does not match. Only Python standard library is needed.
"""

from __future__ import annotations

import argparse
import hashlib
import os
import sys
import time
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

OPTIONAL_WHISPER = [
    (
        "litert-community/whisper-tiny",
        "whisper_tiny_30s_i8.tflite",
        ".tools/models/whisper-tiny/whisper_tiny_30s_i8.tflite",
        41_116_288,
        "6748ac565a228c4a00b18d11ea1e2fd7cead3db6fba94e3f0bf35756b13ba4a9",
    ),
    (
        "openai/whisper-tiny",
        "tokenizer.json",
        ".tools/models/whisper-tiny/tokenizer.json",
        2_480_466,
        "27fc476bfe7f17299480be2273fc0608e4d5a99aba2ab5dec5374b4482d1a566",
    ),
    (
        "litert-community/whisper-base",
        "whisper_base_30s_i8.tflite",
        ".tools/models/whisper-base/whisper_base_30s_i8.tflite",
        77_012_960,
        "f6943d9d293138850b729e074057956c664891c57837692b1bac4608c4506cd1",
    ),
    (
        "openai/whisper-base",
        "tokenizer.json",
        ".tools/models/whisper-base/tokenizer.json",
        2_480_466,
        "27fc476bfe7f17299480be2273fc0608e4d5a99aba2ab5dec5374b4482d1a566",
    ),
]

MODELS = [
    (
        "Luigi/sensevoice-litert",
        "sensevoice_small_q8.tflite",
        ".tools/models/sensevoice-small/sensevoice_small_q8.tflite",
        257_388_128,
        "555d53c6948d4c3ef22e45760690bc479d1402e2c4e23e4db54cc69160726a60",
    ),
    (
        "Luigi/sensevoice-litert",
        "tokens.txt",
        ".tools/models/sensevoice-small/tokens.txt",
        315_894,
        "f449eb28dc567533d7fa59be34e2abca8784f771850c78a47fb731a31429a1dc",
    ),
    (
        "Luigi/sensevoice-litert",
        "cmvn.json",
        ".tools/models/sensevoice-small/cmvn.json",
        23_220,
        "44e455d337799ff516dfb05137dc55ba020c0c3300c4e098856cf03b46c74f47",
    ),
]

OPTIONAL_WHISPER_SMALL = [
    (
        "DocWolle/whisper_tflite_models",
        "whisper-small-transcribe-translate.tflite",
        ".tools/models/whisper-small-docwolle/whisper-small-transcribe-translate.tflite",
        248_684_440,
        "538e291429af5fa4dc4a4acedb72e370bafb43144d7308b16de2f5cab658b122",
    ),
    (
        "openai/whisper-small",
        "tokenizer.json",
        ".tools/models/whisper-small-docwolle/tokenizer.json",
        2_480_466,
        "27fc476bfe7f17299480be2273fc0608e4d5a99aba2ab5dec5374b4482d1a566",
    ),
]


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def download(url: str, destination: Path, expected_sha: str) -> bool:
    if destination.exists() and destination.stat().st_size > 0:
        if sha256(destination) == expected_sha:
            print(f"cached  {destination} ({destination.stat().st_size} bytes)")
            return True
        print(f"hash mismatch in cache, re-downloading {destination}")
        destination.unlink()
    destination.parent.mkdir(parents=True, exist_ok=True)
    part = destination.with_suffix(destination.suffix + ".part")
    for attempt in range(1, 4):
        try:
            print(f"GET {url} (attempt {attempt})", flush=True)
            request = urllib.request.Request(url, headers={"User-Agent": "MementoPhase1Fetcher/1.0"})
            with urllib.request.urlopen(request, timeout=60) as response, part.open("wb") as handle:
                while True:
                    chunk = response.read(1 << 19)
                    if not chunk:
                        break
                    handle.write(chunk)
            digest = sha256(part)
            if digest != expected_sha:
                raise ValueError(f"sha256 mismatch: got {digest}, expected {expected_sha}")
            part.replace(destination)
            print(f"saved   {destination} ({destination.stat().st_size} bytes)")
            return True
        except Exception as exc:  # noqa: BLE001
            print(f"failed: {type(exc).__name__}: {exc}", flush=True)
            if part.exists():
                part.unlink()
            time.sleep(1.0)
    return False


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--with-whisper", action="store_true", help="also fetch Whisper Tiny/Base")
    parser.add_argument("--with-whisper-small", action="store_true",
                        help="also fetch Whisper-Small (DocWolle) for the optional comparison")
    args = parser.parse_args()
    endpoint = os.environ.get("HF_ENDPOINT", "https://hf-mirror.com").rstrip("/")
    items = list(MODELS)
    if args.with_whisper or args.with_whisper_small:
        items.extend(OPTIONAL_WHISPER)
    if args.with_whisper_small:
        items.extend(OPTIONAL_WHISPER_SMALL)
    failures = 0
    for repo, filename, relative, _, expected_sha in items:
        if not download(f"{endpoint}/{repo}/resolve/main/{filename}", ROOT / relative, expected_sha):
            failures += 1
    if not download(
        "https://raw.githubusercontent.com/snakers4/silero-vad/v6.2/src/silero_vad/data/silero_vad_16k_op15.onnx",
        ROOT / ".tools/models/silero-vad/silero_vad_16k_op15.onnx",
        "7ed98ddbad84ccac4cd0aeb3099049280713df825c610a8ed34543318f1b2c49",
    ):
        failures += 1
    if failures:
        print(f"{failures} file(s) failed; see benchmarks/models/README.md for manual URLs.", file=sys.stderr)
        return 1
    print("all selected model files are present and checksum-verified.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
