#!/usr/bin/env python3
"""Fetch the first N usable FLEURS test clips for Memento Phase 8 evaluation.

Requires network access to hf-mirror.com (or HF_ENDPOINT), requests, and the TSV metadata.
The script streams each language's test.tar.gz and stops as soon as enough clips are found;
it does not download the full ~0.5 GB language archive.

Usage:
    python benchmarks/fetch_fleurs_corpus.py [--zh 30] [--en 20]
"""
from __future__ import annotations

import argparse
import glob
import io
import json
import os
import sys
import tarfile
import time
from pathlib import Path

import numpy as np
import requests
from scipy.io import wavfile

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app" / "src" / "androidTest" / "assets" / "phase8"
MIRROR = os.environ.get("HF_ENDPOINT", "https://hf-mirror.com")
LANGS = {
    "zh": ("cmn_hans_cn", "zh", 30),
    "en": ("en_us", "en", 20),
}
MIN_DURATION_S = 2.0
MAX_DURATION_S = 11.0


def tsv_rows(config: str) -> dict[str, tuple[str, float, str]]:
    cache_path = ROOT / ".tools" / "fleurs" / f"{config}_test.tsv"
    candidates = glob.glob(str(ROOT / ".tools" / "fleurs" / "**" / f"data/{config}/test.tsv"), recursive=True)
    if cache_path.exists():
        candidates.insert(0, str(cache_path))
    if not candidates:
        cache_path.parent.mkdir(parents=True, exist_ok=True)
        url = f"{MIRROR}/datasets/google/fleurs/resolve/main/data/{config}/test.tsv"
        print(f"[{config}] downloading metadata {url}", flush=True)
        response = requests.get(url, timeout=120)
        response.raise_for_status()
        cache_path.write_bytes(response.content)
        candidates = [str(cache_path)]
    path = candidates[0]
    rows: dict[str, tuple[str, float, str]] = {}
    for line in open(path, encoding="utf-8").read().splitlines():
        cols = line.split("\t")
        if len(cols) < 6:
            continue
        filename = cols[1]
        raw_reference = cols[2]
        try:
            samples = int(cols[5])
        except ValueError:
            continue
        duration = samples / 16_000.0
        rows[filename] = (raw_reference, duration, cols[0])
    return rows


def write_normalized_wav(raw_bytes: bytes, destination: Path) -> None:
    """Convert FLEURS float WAV to 16 kHz mono PCM16 peak-normalized to 0.9 (Phase 1 convention)."""
    sample_rate, data = wavfile.read(io.BytesIO(raw_bytes))
    if sample_rate != 16_000:
        raise RuntimeError(f"unexpected sample rate {sample_rate} in {destination.name}")
    if data.ndim != 1:
        raise RuntimeError(f"expected mono FLEURS audio, got shape {data.shape}")
    float_data = data.astype(np.float64)
    if not np.issubdtype(data.dtype, np.floating):
        float_data = float_data / 32768.0
    peak = float(np.max(np.abs(float_data))) if float_data.size else 0.0
    if peak <= 0.0:
        raise RuntimeError(f"silent clip {destination.name}")
    normalized = np.clip(float_data / peak * 0.9, -1.0, 1.0)
    pcm16 = np.round(normalized * 32767.0).astype(np.int16)
    wavfile.write(str(destination), sample_rate, pcm16)


def fetch_language(key: str, config: str, count: int, rows: dict[str, tuple[str, float, str]], manifest: list[dict]) -> None:
    url = f"{MIRROR}/datasets/google/fleurs/resolve/main/data/{config}/audio/test.tar.gz"
    print(f"[{key}] streaming {url}", flush=True)
    started = time.time()
    response = requests.get(url, stream=True, timeout=(20, 120), allow_redirects=True)
    response.raise_for_status()
    found = 0
    try:
        archive = tarfile.open(fileobj=response.raw, mode="r|gz")
        for member in archive:
            if not member.isfile():
                continue
            basename = member.name.rsplit("/", 1)[-1]
            info = rows.get(basename)
            if info is None:
                continue
            reference, duration, speaker = info
            if not (MIN_DURATION_S <= duration <= MAX_DURATION_S):
                continue
            found += 1
            clip_id = f"{key}_{found:02d}"
            wav_path = OUT / f"{clip_id}.wav"
            extracted = archive.extractfile(member)
            if extracted is None:
                raise RuntimeError(f"cannot read {member.name}")
            write_normalized_wav(extracted.read(), wav_path)
            manifest.append({
                "id": clip_id,
                "file": wav_path.name,
                "language": key,
                "reference": reference,
                "duration_s": round(duration, 3),
                "speaker_id": speaker,
                "source": "Google FLEURS test split (CC-BY-4.0; Conneau et al., 2022, arXiv:2205.12446)",
            })
            print(f"[{key}] {clip_id} {basename} {duration:.2f}s reference={reference[:60]}", flush=True)
            if found >= count:
                break
    finally:
        response.close()
    if found < count:
        raise SystemExit(f"only found {found}/{count} clips for {key}")
    print(f"[{key}] done: {found} clips in {time.time() - started:.1f}s", flush=True)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--zh", type=int, default=30)
    parser.add_argument("--en", type=int, default=20)
    args = parser.parse_args()
    OUT.mkdir(parents=True, exist_ok=True)
    # Remove any previous generated clips so the manifest stays in sync.
    for old in OUT.glob("*.wav"):
        old.unlink()
    manifest: list[dict] = []
    for key, (config, language, _) in LANGS.items():
        count = args.zh if key == "zh" else args.en
        fetch_language(language, config, count, tsv_rows(config), manifest)
    (OUT / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
    (OUT / "SOURCES.md").write_text(
        "# Phase 8 FLEURS evaluation subset\n\n"
        "Clips are from the Google FLEURS test split (`cmn_hans_cn` / `en_us`), fetched via\n"
        "`hf-mirror.com` and selected for 2–11 s duration. License: CC-BY-4.0\n"
        "(Conneau et al., 2022, arXiv:2205.12446). For evaluation only; not distributed in the app.\n",
        encoding="utf-8",
    )
    print(f"wrote {len(manifest)} clips and manifest to {OUT}", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
