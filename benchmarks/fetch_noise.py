#!/usr/bin/env python3
"""Fetch real ambient noise clips (hospital/ambient recordings) for Phase 9 noise-mixing evaluation.

Source: Willy030125/ambient_noise_audio (CC license per dataset card; sources cited in its README).
Downloads the small training parquet (only file references; audio is in data/audio/train.tgz 41MB).
Extracts up to N clips and writes 16 kHz mono PCM16 WAV files to app/src/androidTest/assets/phase9/noise.
"""
from __future__ import annotations

import io
import json
import sys
import tarfile
import time
from pathlib import Path

import numpy as np
import requests
from scipy.io import wavfile

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app" / "src" / "androidTest" / "assets" / "phase9" / "noise"
CACHE = ROOT / ".tools" / "noise"
URL = "https://hf-mirror.com/datasets/Willy030125/ambient_noise_audio/resolve/main/data/audio/train.tgz"
COUNT = 6


def to_mono_16k(data: np.ndarray, rate: int) -> np.ndarray:
    arr = data.astype(np.float64)
    if not np.issubdtype(data.dtype, np.floating):
        arr = arr / 32768.0
    if arr.ndim > 1:
        arr = arr.mean(axis=1)
    if rate != 16_000:
        # simple linear resample
        n = max(1, int(round(arr.size * 16_000 / rate)))
        x_old = np.linspace(0, 1, arr.size, endpoint=False)
        x_new = np.linspace(0, 1, n, endpoint=False)
        arr = np.interp(x_new, x_old, arr)
    return arr


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    CACHE.mkdir(parents=True, exist_ok=True)
    tgz = CACHE / "ambient_noise_train.tgz"
    if not (tgz.exists() and tgz.stat().st_size > 1_000_000):
        print("downloading", URL, flush=True)
        with requests.get(URL, stream=True, timeout=(20, 120)) as r:
            r.raise_for_status()
            with tgz.open("wb") as f:
                for chunk in r.iter_content(1024 * 1024):
                    if chunk:
                        f.write(chunk)
    info = []
    # First pass: stream the tgz and collect WAV members; keep each full clip.
    try:
        tf = tarfile.open(tgz, "r:gz")
    except tarfile.ReadError:
        raise SystemExit("unexpected archive format")
    members = [m for m in tf.getmembers() if m.isfile() and m.name.lower().endswith(".wav")]
    print("wav members", len(members), flush=True)
    picked = 0
    for m in members:
        if picked >= COUNT:
            break
        f = tf.extractfile(m)
        if f is None:
            continue
        blob = f.read()
        try:
            rate, data = wavfile.read(io.BytesIO(blob))
        except Exception:
            continue
        arr = to_mono_16k(data, rate)
        if arr.size < 16_000 * 2:
            continue
        # Clip to 8 s max and peak-normalize to 0.25 (ambient noise should stay below speech)
        max_n = 16_000 * 8
        arr = arr[:max_n]
        peak = float(np.max(np.abs(arr)))
        if peak <= 0:
            continue
        pcm = np.round(arr / peak * 0.25 * 32767).astype(np.int16)
        picked += 1
        name = f"ambient_{picked:02d}.wav"
        wavfile.write(str(OUT / name), 16_000, pcm)
        info.append({"id": f"ambient_{picked:02d}", "file": f"noise/{name}", "source": m.name, "duration_s": round(arr.size / 16_000, 2)})
        print(f"picked {name} from {m.name} ({arr.size / 16000:.2f}s)", flush=True)
    tf.close()
    (OUT / "manifest.json").write_text(json.dumps(info, ensure_ascii=False, indent=2), encoding="utf-8")
    (OUT / "SOURCES.md").write_text(
        "# Phase 9 ambient noise sources\n\n"
        "Extracted from `Willy030125/ambient_noise_audio` (https://huggingface.co/datasets/Willy030125/ambient_noise_audio),\n"
        "dataset card license: `cc`. The dataset's README cites collections from Kaggle (hospital-ambient-noise,\n"
        "ambient-noise, audio-noise-dataset, audiodata) and Myrtle/CAIMAN-ASR-BackgroundNoise; verify upstream\n"
        "terms before redistribution. Used here only as test fixtures; not shipped in the app.\n",
        encoding="utf-8",
    )
    print("wrote", len(info), "noise clips", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
