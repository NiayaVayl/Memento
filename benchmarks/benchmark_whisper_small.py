#!/usr/bin/env python3
"""Exploratory 4-clip smoke benchmark for Whisper-Small (DocWolle TFLite, MIT).

This model was evaluated only as an optional comparison; it is not part of the recommended
route. Its TFLite graph bundles the full 450-step generation loop (serving_transcribe), takes a
single 80x3000 log-mel and returns int32 token ids. It emits Traditional Chinese, so scoring uses
OpenCC t2s before CER/WER computation (as does the report).

Usage:
    python scripts/fetch_models.py --with-whisper-small
    PYTHONPATH=.tools/py python benchmarks/benchmark_whisper_small.py
Outputs: benchmarks/results/whisper_small_smoke.json / .md
"""

from __future__ import annotations

import json
import time
import unicodedata
from pathlib import Path

import numpy as np
from ai_edge_litert.interpreter import Interpreter
from tokenizers import Tokenizer

from whisper_tflite import load_audio_16k, log_mel_spectrogram

ROOT = Path(__file__).resolve().parent.parent
MODEL_DIR = ROOT / ".tools/models/whisper-small-docwolle"
AUDIO_DIR = ROOT / "benchmarks/audio"
OUT_DIR = ROOT / "benchmarks/results"
CLIP_IDS = ["jfk_en", "cosyvoice_zh", "fleurs_zh_01", "fleurs_en_01"]


def levenshtein(a, b) -> int:
    prev = list(range(len(b) + 1))
    for i, ca in enumerate(a, 1):
        cur = [i]
        for j, cb in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (ca != cb)))
        prev = cur
    return prev[-1]


def normalize(text: str, opencc, keep_spaces: bool) -> str:
    text = unicodedata.normalize("NFKC", opencc.convert(text)).lower()
    out = []
    for ch in text:
        cat = unicodedata.category(ch)
        if cat[0] in ("P", "S") or cat[0] == "C":
            continue
        if ch.isspace():
            if keep_spaces:
                out.append(" ")
            continue
        out.append(ch)
    return "".join(out).strip()


def main() -> int:
    import sys

    sys.path.insert(0, str(ROOT / ".tools/py"))
    from opencc import OpenCC

    opencc = OpenCC("t2s")
    manifest = {m["id"]: m for m in json.loads((AUDIO_DIR / "manifest.json").read_text(encoding="utf-8"))}
    interpreter = Interpreter(
        model_path=str(MODEL_DIR / "whisper-small-transcribe-translate.tflite"), num_threads=4
    )
    interpreter.allocate_tensors()
    runner = interpreter.get_signature_runner("serving_transcribe")
    tokenizer = Tokenizer.from_file(str(MODEL_DIR / "tokenizer.json"))
    report = {
        "generated_at": time.strftime("%Y-%m-%dT%H:%M:%S%z"),
        "model": {
            "label": "Whisper-Small transcribe-translate (DocWolle/MIT) — exploratory smoke",
            "model_file": str((MODEL_DIR / "whisper-small-transcribe-translate.tflite").relative_to(ROOT)),
            "model_bytes": (MODEL_DIR / "whisper-small-transcribe-translate.tflite").stat().st_size,
            "signature": "serving_transcribe",
            "input": "float32[1,80,3000]",
            "output": "int32[1,451]",
            "note": "Traditional Chinese output converted with OpenCC t2s before scoring; not a full benchmark.",
        },
        "runs": [],
    }
    for clip_id in CLIP_IDS:
        item = manifest[clip_id]
        audio, _ = load_audio_16k(AUDIO_DIR / item["file"])
        mel = log_mel_spectrogram(audio)
        t0 = time.perf_counter()
        out = runner(input_features=mel[None, :, :].astype(np.float32))
        elapsed_ms = (time.perf_counter() - t0) * 1000.0
        sequence = [int(x) for x in out["sequences"][0] if int(x) not in (50257, 50258)]
        raw_text = tokenizer.decode(sequence, skip_special_tokens=True).strip()
        simplified = opencc.convert(raw_text)
        if item["language"] == "zh":
            ref = normalize(item["reference"], opencc, keep_spaces=False)
            hyp = normalize(raw_text, opencc, keep_spaces=False)
            dist = levenshtein(ref, hyp)
            metrics = {"cer": round(dist / len(ref), 4), "cer_edits": dist, "cer_ref_len": len(ref)}
        else:
            ref = normalize(item["reference"], opencc, keep_spaces=True).split()
            hyp = normalize(raw_text, opencc, keep_spaces=True).split()
            dist = levenshtein(ref, hyp)
            metrics = {"wer": round(dist / len(ref), 4), "wer_word_edits": dist, "wer_ref_words": len(ref)}
        run = {
            "id": clip_id,
            "language": item["language"],
            "duration_s": round(audio.size / 16000, 3),
            "total_ms": round(elapsed_ms, 2),
            "raw_text": raw_text,
            "simplified_text": simplified,
            **metrics,
        }
        report["runs"].append(run)
        print(f"{clip_id:14s} {item['language']} {elapsed_ms:8.1f}ms metric="
              f"{metrics.get('cer', metrics.get('wer'))}", flush=True)

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    (OUT_DIR / "whisper_small_smoke.json").write_text(
        json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8"
    )
    lines = [
        "# Whisper-Small (DocWolle) exploratory smoke (Phase 1)\n",
        f"- Model: `{report['model']['model_file']}` ({report['model']['model_bytes']} bytes), MIT",
        "- 4 clips only; Traditional Chinese converted with OpenCC t2s for scoring; host CPU 4 threads XNNPACK.",
        "",
        "| Clip | Lang | Duration (s) | Time (ms) | Reference | Hypothesis (simplified) | Metric |",
        "|---|---|---:|---:|---|---|---|",
    ]
    for run in report["runs"]:
        metric_name = "CER" if "cer" in run else "WER"
        metric = run.get("cer", run.get("wer"))
        ref = manifest[run["id"]]["reference"].replace("|", "\\|")
        hyp = run["simplified_text"].replace("|", "\\|").replace("\n", " ")
        lines.append(
            f"| {run['id']} | {run['language']} | {run['duration_s']:.2f} | {run['total_ms']:.1f} | {ref} | {hyp} | {metric_name} {metric * 100:.2f}% |"
        )
    lines.append("")
    (OUT_DIR / "whisper_small_smoke.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("wrote whisper_small_smoke.json/.md", flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
