#!/usr/bin/env python3
"""Generate Phase 3 feature/reference fixtures for the Android implementation.

Run from the repository root after `python scripts/fetch_models.py`:

    PYTHONPATH=.tools/py python benchmarks/make_fixtures.py

Writes (all committed, small):
  app/src/test/resources/phase3/cosyvoice_zh.wav
  app/src/test/resources/phase3/cmvn.json
  app/src/test/resources/phase3/fbank_cosyvoice_zh.bin       # float32 [frames, 80]
  app/src/test/resources/phase3/sensevoice_features_cosyvoice_zh.bin  # float32 [lfr, 560]
  app/src/test/resources/phase3/features_meta.json
  app/src/androidTest/assets/phase3/cosyvoice_zh.wav
  app/src/androidTest/assets/phase3/fleurs_zh_01.wav
  app/src/androidTest/assets/phase3/expectations.json

The reference fbank uses the exact Phase 1 Python pipeline (`kaldi_native_fbank` defaults plus
the SenseVoice overrides: Hamming, 80 bins, dither 0, 25/10 ms, 16 kHz); LFR(7,6) and CMVN are
the official SenseVoice front-end steps.
"""

from __future__ import annotations

import json
import shutil
import sys
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))

from benchmarks.whisper_tflite import load_audio_16k  # noqa: E402
from benchmarks.sensevoice_tflite import apply_lfr, kaldi_fbank  # noqa: E402

AUDIO = ROOT / "benchmarks/audio"
TEST_RES = ROOT / "app/src/test/resources/phase3"
ANDROID_ASSETS = ROOT / "app/src/androidTest/assets/phase3"
MODEL_DIR = ROOT / ".tools/models/sensevoice-small"

E2E_CLIPS = ["cosyvoice_zh", "fleurs_zh_01"]


def main() -> int:
    TEST_RES.mkdir(parents=True, exist_ok=True)
    ANDROID_ASSETS.mkdir(parents=True, exist_ok=True)

    # Feature-parity fixtures for a real 3.48 s clip (short enough for JVM tests).
    clip = AUDIO / "cosyvoice_zh.wav"
    shutil.copyfile(clip, TEST_RES / "cosyvoice_zh.wav")
    shutil.copyfile(MODEL_DIR / "cmvn.json", TEST_RES / "cmvn.json")

    audio, _ = load_audio_16k(clip)
    fbank = kaldi_fbank(audio)
    cmvn = json.loads((MODEL_DIR / "cmvn.json").read_text(encoding="utf-8"))
    shift = np.asarray(cmvn["shift"], dtype=np.float32)
    scale = np.asarray(cmvn["scale"], dtype=np.float32)
    lfr = (apply_lfr(fbank, 7, 6) + shift[None, :]) * scale[None, :]
    fbank.astype("<f4").tofile(TEST_RES / "fbank_cosyvoice_zh.bin")
    lfr.astype("<f4").tofile(TEST_RES / "sensevoice_features_cosyvoice_zh.bin")
    (TEST_RES / "features_meta.json").write_text(
        json.dumps(
            {
                "clip": "cosyvoice_zh.wav",
                "sample_count": int(audio.size),
                "sample_rate": 16000,
                "fbank_frames": int(fbank.shape[0]),
                "lfr_frames": int(lfr.shape[0]),
                "dim": int(lfr.shape[1]),
                "fbank_bytes": int(fbank.size * 4),
                "lfr_bytes": int(lfr.size * 4),
                "note": (
                    "Reference generated with kaldi_native_fbank 1.24.0 defaults used in Phase 1 "
                    "(Slaney mel scale + Slaney norm) and SenseVoice overrides: Hamming, 80 bins, "
                    "dither 0, 25/10 ms, 16 kHz, snip_edges."
                ),
            },
            indent=2,
        ),
        encoding="utf-8",
    )

    # Android end-to-end audio/expectation fixtures.
    expectations = {}
    benchmark = json.loads((ROOT / "benchmarks/results/sensevoice_benchmark.json").read_text(encoding="utf-8"))
    runs = {(r["id"], r["mode"]): r for r in benchmark["runs"]}
    manifest = {m["id"]: m for m in json.loads((AUDIO / "manifest.json").read_text(encoding="utf-8"))}
    for clip_id in E2E_CLIPS:
        shutil.copyfile(AUDIO / f"{clip_id}.wav", ANDROID_ASSETS / f"{clip_id}.wav")
        run = runs.get((clip_id, "auto"))
        if run is None:
            raise RuntimeError(f"missing benchmark run for {clip_id}")
        expectations[clip_id] = {
            "expected_text": run["hypothesis"],
            "reference": manifest[clip_id]["reference"],
            "note": (
                "Phase 1 Python LiteRT 2.4.1 full-clip transcript, language=auto, "
                "textnorm=withitn. The streaming engine stitches windows, so tests compare "
                "normalized text/character error rate rather than exact full-clip token ids."
            ),
        }
    (ANDROID_ASSETS / "expectations.json").write_text(
        json.dumps(expectations, ensure_ascii=False, indent=2), encoding="utf-8"
    )

    print(
        f"fixtures: samples={audio.size} fbank_frames={fbank.shape[0]} lfr_frames={lfr.shape[0]} "
        f"fbank_bytes={fbank.size * 4} lfr_bytes={lfr.size * 4}",
        flush=True,
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
