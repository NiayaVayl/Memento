#!/usr/bin/env python3
"""Benchmark SenseVoice-Small Q8 LiteRT on the Phase 1 real-speech manifest.

Usage (from repository root):
    PYTHONPATH=.tools/py python benchmarks/benchmark_sensevoice.py
"""

from __future__ import annotations

import gc
import json
import os
import sys
import time
import unicodedata
from pathlib import Path

import numpy as np

from sensevoice_tflite import SenseVoiceTflite, SAMPLE_RATE
from whisper_tflite import load_audio_16k

ROOT = Path(__file__).resolve().parent.parent
MODEL_PATH = ROOT / ".tools/models/sensevoice-small/sensevoice_small_q8.tflite"
TOKENS_PATH = ROOT / ".tools/models/sensevoice-small/tokens.txt"
CMVN_PATH = ROOT / ".tools/models/sensevoice-small/cmvn.json"


def rss_mb() -> float:
    try:
        import psutil  # type: ignore

        return psutil.Process(os.getpid()).memory_info().rss / (1024 * 1024)
    except Exception:
        return float("nan")


def normalize_text(text: str, remove_spaces: bool) -> str:
    text = unicodedata.normalize("NFKC", text).lower()
    keep = []
    for ch in text:
        cat = unicodedata.category(ch)
        if cat[0] in ("P", "S") or cat[0] == "C":
            continue
        if ch.isspace():
            if not remove_spaces:
                keep.append(" ")
            continue
        keep.append(ch)
    return "".join(keep).strip()


def levenshtein(a, b) -> int:
    if a == b:
        return 0
    if not a:
        return len(b)
    if not b:
        return len(a)
    prev = list(range(len(b) + 1))
    for i, ca in enumerate(a, 1):
        cur = [i]
        for j, cb in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (ca != cb)))
        prev = cur
    return prev[-1]


def evaluate(reference: str, language: str, hypothesis: str) -> dict:
    han = sum(1 for ch in hypothesis if "\u4e00" <= ch <= "\u9fff")
    latin = sum(1 for ch in hypothesis if "a" <= ch.lower() <= "z")
    out = {"hypothesis": hypothesis, "han_chars": han, "latin_chars": latin,
           "contains_zh": han > 0, "contains_en": latin >= 3}
    if language == "zh":
        r = normalize_text(reference, True)
        h = normalize_text(hypothesis, True)
        d = levenshtein(r, h)
        out.update({"cer": round(d / len(r), 4) if r else 0.0, "cer_edits": d, "cer_ref_len": len(r)})
    elif language == "en":
        r = normalize_text(reference, False).split()
        h = normalize_text(hypothesis, False).split()
        d = levenshtein(r, h)
        out.update({"wer": round(d / len(r), 4) if r else 0.0, "wer_word_edits": d, "wer_ref_words": len(r)})
    elif language == "mixed":
        r = normalize_text(reference, True)
        h = normalize_text(hypothesis, True)
        d = levenshtein(r, h)
        out.update({"mixed_cer": round(d / len(r), 4) if r else 0.0, "mixed_edits": d, "mixed_ref_len": len(r)})
    return out


def main() -> int:
    threads = 4
    repeats = 2
    audio_dir = ROOT / "benchmarks/audio"
    out_dir = ROOT / "benchmarks/results"
    manifest = json.loads((audio_dir / "manifest.json").read_text(encoding="utf-8"))

    clips = []
    for item in manifest:
        audio, _ = load_audio_16k(audio_dir / item["file"])
        clips.append({"item": item, "audio": audio})

    gc.collect()
    rss_before = rss_mb()
    model = SenseVoiceTflite(MODEL_PATH, TOKENS_PATH, CMVN_PATH, num_threads=threads)
    rss_after = rss_mb()
    report = {
        "generated_at": time.strftime("%Y-%m-%dT%H:%M:%S%z"),
        "model": {
            "label": "SenseVoice-Small Q8 (Luigi/sensevoice-litert, dynamic int8, CTC buckets)",
            "model_file": str(MODEL_PATH.relative_to(ROOT)),
            "model_bytes": MODEL_PATH.stat().st_size,
            "model_mb": round(MODEL_PATH.stat().st_size / 1e6, 2),
            "tokens_bytes": TOKENS_PATH.stat().st_size,
            "cmvn_bytes": CMVN_PATH.stat().st_size,
            "load_ms": round(model.load_ms, 2),
            "rss_before_mb": round(rss_before, 1),
            "rss_after_load_mb": round(rss_after, 1),
            "rss_delta_mb": round(rss_after - rss_before, 1),
            "threads": threads,
            "textnorm": "withitn",
        },
        "runs": [],
    }

    for clip in clips:
        item = clip["item"]
        lang = item["language"]
        modes = ["auto", "zh" if lang == "zh" else "en"]
        if lang == "mixed":
            modes = ["auto", "zh", "en"]
        features = None
        feature_ms_once = None
        for mode in modes:
            times = []
            result = None
            for rep in range(repeats):
                r = model.transcribe(clip["audio"], language=mode, textnorm="withitn")
                times.append(r.total_ms)
                if result is None:
                    result = r
                elif r.text != result.text:
                    print(f"WARN text changed: {item['id']} {mode}", flush=True)
            metrics = evaluate(item["reference"], lang, result.text)
            best_total = min(times)
            run = {
                "id": item["id"],
                "language": lang,
                "mode": mode,
                "detected_language": result.language_detected,
                "signature": result.signature,
                "duration_s": round(clip["audio"].size / SAMPLE_RATE, 3),
                "lfr_frames": result.lfr_frames,
                "feature_ms": round(result.feature_ms, 2),
                "inference_ms": round(result.inference_ms, 2),
                "total_ms_best": round(best_total, 2),
                "total_ms_repeats": [round(t, 2) for t in times],
                "rtf_clip": round(best_total / ((clip["audio"].size / SAMPLE_RATE) * 1000.0), 4),
                "rtf_30s_window": round(best_total / 30000.0, 4),
                **metrics,
            }
            report["runs"].append(run)
            metric = metrics.get("cer", metrics.get("wer", metrics.get("mixed_cer")))
            print(f"  {item['id']:15s} {mode:4s} det={str(result.language_detected):5s} {result.signature:6s} "
                  f"total={best_total:7.1f}ms metric={metric} zh/en={metrics['han_chars']}/{metrics['latin_chars']}",
                  flush=True)
    report["rss_after_benchmark_mb"] = round(rss_mb(), 1)
    (out_dir / "sensevoice_benchmark.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    write_markdown(report, manifest, out_dir / "sensevoice_benchmark.md")
    print("wrote sensevoice_benchmark.json/.md", flush=True)
    return 0


def write_markdown(report: dict, manifest: list[dict], path: Path) -> None:
    ref_map = {m["id"]: m["reference"] for m in manifest}
    m = report["model"]
    lines = ["# SenseVoice-Small Q8 LiteRT desktop benchmark (Phase 1)\n"]
    lines.append(f"- Generated: {report['generated_at']}")
    lines.append(f"- Model: `{m['model_file']}` ({m['model_mb']} MB, {m['model_bytes']} bytes); tokens {m['tokens_bytes']} bytes; cmvn {m['cmvn_bytes']} bytes")
    lines.append(f"- Load+allocate: {m['load_ms']} ms; RSS before {m['rss_before_mb']} MB → after load {m['rss_after_load_mb']} MB (+{m['rss_delta_mb']} MB) → after benchmark {report['rss_after_benchmark_mb']} MB")
    lines.append(f"- Host threads={m['threads']}, textnorm={m['textnorm']}, repeats=2; timing on this host CPU (XNNPACK), not an Android device.\n")
    lines.append("| Clip | Lang | Mode | Detected | Dur (s) | Signature | LFR | Best total (ms) | Inference (ms) | RTF clip | RTF 30s | CER/WER |")
    lines.append("|---|---|---|---|---:|---|---:|---:|---:|---:|---:|---:|")
    for r in report["runs"]:
        metric = r.get("cer", r.get("wer", r.get("mixed_cer")))
        name = "CER" if "cer" in r else ("WER" if "wer" in r else "mixedCER")
        lines.append(f"| {r['id']} | {r['language']} | {r['mode']} | {r['detected_language']} | {r['duration_s']:.2f} | {r['signature']} | {r['lfr_frames']} | {r['total_ms_best']:.1f} | {r['inference_ms']:.1f} | {r['rtf_clip']:.3f} | {r['rtf_30s_window']:.3f} | {name} {metric * 100:.2f}% |")
    lines.append("")
    lines.append("## Transcripts\n")
    lines.append("| Clip | Mode | Reference | Hypothesis |")
    lines.append("|---|---|---|---|")
    for r in report["runs"]:
        ref = ref_map.get(r["id"], "").replace("|", "\\|")
        hyp = r["hypothesis"].replace("|", "\\|").replace("\n", " ")
        lines.append(f"| {r['id']} | {r['mode']} | {ref} | {hyp} |")
    lines.append("")
    for lang, metric_key, label in [("zh", "cer", "Chinese CER"), ("en", "wer", "English WER")]:
        vals = [r for r in report["runs"] if r["language"] == lang and r["mode"] == "auto"]
        if vals:
            macro = sum(r[metric_key] for r in vals) / len(vals)
            ref_len = sum(r[f"{metric_key}_ref_{'len' if metric_key == 'cer' else 'words'}"] for r in vals)
            edits = sum(r[f"{metric_key}_edits" if metric_key == "cer" else "wer_word_edits"] for r in vals)
            lines.append(f"- Auto mode {label}: macro average {macro * 100:.2f}%, corpus-level {edits / ref_len * 100:.2f}% ({edits}/{ref_len}); clips={len(vals)}")
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


if __name__ == "__main__":
    raise SystemExit(main())
