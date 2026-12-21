#!/usr/bin/env python3
"""Probe/download SEAME Mandarin-English code-switching dev shard from hf-mirror and extract a small set of clips.

Usage: python benchmarks/fetch_seame.py [--count 20]
Writes selected clips (16 kHz mono PCM16, peak 0.9) + manifest.json to app/src/androidTest/assets/phase9.
"""
from __future__ import annotations

import argparse
import io
import json
import sys
import time
from pathlib import Path

import numpy as np
import requests
from scipy.io import wavfile

ROOT = Path(__file__).resolve().parent.parent
TOOLS = ROOT / ".tools" / "seame"
OUT = ROOT / "app" / "src" / "androidTest" / "assets" / "phase9"
MIRROR = "https://hf-mirror.com"
URL = f"{MIRROR}/datasets/AudioLLMs/seame_dev_man/resolve/main/seame_dev_man/train-00000-of-00001.parquet"
PARQUET = TOOLS / "seame_dev_man.parquet"


def download() -> None:
    TOOLS.mkdir(parents=True, exist_ok=True)
    if PARQUET.exists() and PARQUET.stat().st_size > 200_000_000:
        print("using cached parquet", PARQUET.stat().st_size, flush=True)
        return
    print("downloading", URL, flush=True)
    started = time.time()
    with requests.get(URL, stream=True, timeout=(20, 120), allow_redirects=True) as r:
        r.raise_for_status()
        total = int(r.headers.get("content-length", "0"))
        written = 0
        with PARQUET.open("wb") as f:
            for chunk in r.iter_content(1024 * 1024):
                if not chunk:
                    continue
                f.write(chunk)
                written += len(chunk)
                if written % (32 * 1024 * 1024) < len(chunk):
                    print(f"  {written / 1_048_576:.1f}/{total / 1_048_576:.1f} MiB", flush=True)
    print(f"downloaded {PARQUET.stat().st_size} bytes in {time.time() - started:.1f}s", flush=True)


def extract_float_audio(blob: bytes) -> tuple[int, np.ndarray]:
    """Decode the audio bytes stored in the parquet row (WAV or FLAC). Returns (rate, float mono)."""
    if blob[:4] == b"RIFF":
        rate, data = wavfile.read(io.BytesIO(blob))
        arr = data.astype(np.float64)
        if not np.issubdtype(data.dtype, np.floating):
            arr = arr / 32768.0
        if arr.ndim > 1:
            arr = arr.mean(axis=1)
        return rate, arr
    # Fallback: try soundfile if installed
    try:
        import soundfile as sf  # type: ignore
        arr, rate = sf.read(io.BytesIO(blob), always_2d=False)
        arr = arr.astype(np.float64)
        if arr.ndim > 1:
            arr = arr.mean(axis=1)
        return rate, arr
    except Exception as error:
        raise RuntimeError(f"unsupported audio container, magic={blob[:8]!r}: {error}") from error


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--count", type=int, default=20)
    parser.add_argument("--min-seconds", type=float, default=2.0)
    parser.add_argument("--max-seconds", type=float, default=8.0)
    args = parser.parse_args()
    download()
    try:
        import pyarrow.parquet as pq
    except ImportError:
        raise SystemExit("pyarrow is required; run: python -m pip install --target .tools/py pyarrow")
    OUT.mkdir(parents=True, exist_ok=True)
    for old in OUT.glob("*.wav"):
        old.unlink()
    parquet = pq.ParquetFile(PARQUET)
    print("schema:", parquet.schema_arrow, flush=True)
    manifest = []
    index = 0
    try:
        for batch in parquet.iter_batches(batch_size=8):
            rows = batch.to_pylist()
            for row in rows:
                index += 1
                context = row.get("context")
                if isinstance(context, dict):
                    blob = context.get("bytes")
                    path = context.get("path", "")
                else:
                    blob, path = context, ""
                if not blob:
                    continue
                try:
                    rate, audio = extract_float_audio(blob)
                except Exception as error:
                    if index <= 3:
                        print("decode error:", error, flush=True)
                    continue
                if rate != 16_000 or audio.size == 0:
                    continue
                duration = audio.size / rate
                if not (args.min_seconds <= duration <= args.max_seconds):
                    continue
                answer = str(row.get("answer", "")).strip()
                if not answer:
                    continue
                # Prefer clips that actually contain both scripts in the answer.
                has_cjk = any("\u4e00" <= ch <= "\u9fff" for ch in answer)
                has_latin = any(("a" <= ch.lower() <= "z") for ch in answer)
                if not (has_cjk and has_latin):
                    continue
                peak = float(np.max(np.abs(audio)))
                if peak <= 0:
                    continue
                normalized = np.clip(audio / peak * 0.9, -1.0, 1.0)
                pcm16 = np.round(normalized * 32767.0).astype(np.int16)
                clip_id = f"cs_{len(manifest) + 1:02d}"
                wav_path = OUT / f"{clip_id}.wav"
                wavfile.write(str(wav_path), 16_000, pcm16)
                manifest.append({
                    "id": clip_id,
                    "file": wav_path.name,
                    "language": "mixed",
                    "reference": answer,
                    "duration_s": round(duration, 3),
                    "source": "SEAME dev (man) via AudioLLMs/seame_dev_man; Mandarin-English code-switching (Lyu et al., Interspeech 2010)",
                    "original_path": path,
                })
                print(f"{clip_id} {duration:.2f}s answer={answer[:120]}", flush=True)
                if len(manifest) >= args.count:
                    break
            if len(manifest) >= args.count:
                break
    finally:
        pass
    (OUT / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
    (OUT / "SOURCES.md").write_text(
        "# Phase 9 SEAME code-switching subset\n\n"
        "Clips are drawn from `AudioLLMs/seame_dev_man` (SEAME dev, Mandarin-English), the dev split of\n"
        "the SEAME corpus (Lyu et al., Interspeech 2010). SEAME is distributed for research; check its\n"
        "license before redistribution. Here it is used only for local evaluation in test assets and is\n"
        "not included in the app/release APK.\n\n"
        "References are the dataset's `answer` transcription; clips are resampled/peak-normalized to\n"
        "16 kHz mono PCM16 for evaluation. These clips contain intra-sentence Mandarin-English mixing.\n",
        encoding="utf-8",
    )
    print(f"wrote {len(manifest)} clips to {OUT} (scanned {index} rows)", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
