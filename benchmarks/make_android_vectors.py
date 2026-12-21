#!/usr/bin/env python3
"""Generate small Android compatibility vectors consumed by Phase1TfliteCompatTest.

The Android test receives:
  * SenseVoice: precomputed sv_63 features for cosyvoice_zh.wav (exact front-end parity is
    verified on the desktop) and the expected CTC token ids produced by LiteRT Python 2.4.1.
  * Whisper-Tiny: precomputed 80x3000 log-mel for jfk_en.wav and the expected greedy token ids
    for forced-English decoding.

Model binaries themselves are not committed; push them with benchmarks/android/push_vectors.sh.
Outputs are written to benchmarks/android_vectors/.
"""

from __future__ import annotations

import json
from pathlib import Path

import numpy as np

from sensevoice_tflite import SenseVoiceTflite, LFR_N, BUCKETS
from whisper_tflite import WhisperTflite, load_audio_16k, log_mel_spectrogram

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "benchmarks/android_vectors"
AUDIO = ROOT / "benchmarks/audio"


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)

    # ---- SenseVoice-Small Q8 (cosyvoice_zh.wav, language auto, textnorm withitn) ----
    sv = SenseVoiceTflite(
        ROOT / ".tools/models/sensevoice-small/sensevoice_small_q8.tflite",
        ROOT / ".tools/models/sensevoice-small/tokens.txt",
        ROOT / ".tools/models/sensevoice-small/cmvn.json",
        num_threads=4,
    )
    audio, _ = load_audio_16k(AUDIO / "cosyvoice_zh.wav")
    lfr, _, _ = sv.features(audio)
    frames = lfr.shape[0]
    bucket = next(b for b in BUCKETS if frames <= b)
    result = sv.transcribe(audio, language="auto", textnorm="withitn", features=lfr)
    padded = np.zeros((bucket, 560), dtype=np.float32)
    padded[:frames] = lfr
    padded.astype("<f4").tofile(OUT / "sensevoice_sv63_features.bin")
    (OUT / "sensevoice_meta.json").write_text(
        json.dumps(
            {
                "signature": f"sv_{bucket}",
                "lfr_frames": frames,
                "language_id": 0,
                "textnorm_id": 14,
                "expected_token_ids": result.token_ids,
                "expected_text": result.text,
                "note": "Features are padded to the export bucket; valid rows = lfr_frames + 4.",
            },
            ensure_ascii=False,
            indent=2,
        ),
        encoding="utf-8",
    )
    print("sensevoice", f"sv_{bucket}", frames, "frames", len(result.token_ids), "tokens", flush=True)

    # ---- Whisper-Tiny INT8 (jfk_en.wav, forced English prefix) ----
    wh = WhisperTflite(
        ROOT / ".tools/models/whisper-tiny/whisper_tiny_30s_i8.tflite",
        ROOT / ".tools/models/whisper-tiny/tokenizer.json",
        num_threads=4,
    )
    audio, _ = load_audio_16k(AUDIO / "jfk_en.wav")
    mel = log_mel_spectrogram(audio)
    wh_result = wh.transcribe(audio, language="en", mel=mel)
    mel.astype("<f4").tofile(OUT / "whisper_tiny_mel.bin")
    (OUT / "whisper_meta.json").write_text(
        json.dumps(
            {
                "model": "whisper_tiny_30s_i8.tflite",
                "prefix": [50258, 50259, 50359, 50363],
                "eos_token": 50257,
                "context_tokens": 128,
                "expected_generated_token_ids": wh_result.tokens,
                "expected_text": wh_result.text,
                "note": "jfk_en.wav log-mel 80x3000 float32 little-endian; decode with the given prefix and greedy argmax.",
            },
            ensure_ascii=False,
            indent=2,
        ),
        encoding="utf-8",
    )
    print("whisper", len(wh_result.tokens), "tokens", flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
