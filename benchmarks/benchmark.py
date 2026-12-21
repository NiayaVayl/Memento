#!/usr/bin/env python3
"""Benchmark Whisper Tiny/Base TFLite on real Mandarin / English / mixed speech.

Usage (from repository root):
    PYTHONPATH=.tools/py python benchmarks/benchmark.py
    PYTHONPATH=.tools/py python benchmarks/benchmark.py --models tiny base --repeats 2

Outputs:
    benchmarks/results/benchmark.json  (all raw runs and transcripts)
    benchmarks/results/benchmark.md    (human-readable tables)
"""

from __future__ import annotations

import argparse
import ctypes
import gc
import json
import os
import sys
import time
import unicodedata
from pathlib import Path

import numpy as np

from whisper_tflite import (
    EOS_TOKEN,
    SAMPLE_RATE,
    WhisperTflite,
    load_audio_16k,
    log_mel_spectrogram,
    WINDOW_SAMPLES,
)

ROOT = Path(__file__).resolve().parent.parent
MODELS = {
    "tiny": {
        "model": ROOT / ".tools/models/whisper-tiny/whisper_tiny_30s_i8.tflite",
        "tokenizer": ROOT / ".tools/models/whisper-tiny/tokenizer.json",
        "label": "Whisper-Tiny INT8 (LiteRT community)",
    },
    "base": {
        "model": ROOT / ".tools/models/whisper-base/whisper_base_30s_i8.tflite",
        "tokenizer": ROOT / ".tools/models/whisper-base/tokenizer.json",
        "label": "Whisper-Base INT8 (LiteRT community)",
    },
}


def rss_mb() -> float:
    try:
        import psutil  # type: ignore

        return psutil.Process(os.getpid()).memory_info().rss / (1024 * 1024)
    except Exception:
        pass
    try:
        if os.name == "nt":
            class PROCESS_MEMORY_COUNTERS(ctypes.Structure):
                _fields_ = [
                    ("cb", ctypes.c_ulong),
                    ("PageFaultCount", ctypes.c_ulong),
                    ("PeakWorkingSetSize", ctypes.c_size_t),
                    ("WorkingSetSize", ctypes.c_size_t),
                    ("QuotaPeakPagedPoolUsage", ctypes.c_size_t),
                    ("QuotaPagedPoolUsage", ctypes.c_size_t),
                    ("QuotaPeakNonPagedPoolUsage", ctypes.c_size_t),
                    ("QuotaNonPagedPoolUsage", ctypes.c_size_t),
                    ("PagefileUsage", ctypes.c_size_t),
                    ("PeakPagefileUsage", ctypes.c_size_t),
                ]

            counters = PROCESS_MEMORY_COUNTERS()
            counters.cb = ctypes.sizeof(counters)
            handle = ctypes.windll.kernel32.GetCurrentProcess()
            ctypes.windll.psapi.GetProcessMemoryInfo(handle, ctypes.byref(counters), counters.cb)
            return counters.WorkingSetSize / (1024 * 1024)
    except Exception:
        pass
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


def char_error_rate(ref: str, hyp: str) -> tuple[float, int, int]:
    r = normalize_text(ref, remove_spaces=True)
    h = normalize_text(hyp, remove_spaces=True)
    dist = levenshtein(r, h)
    return (dist / len(r) if r else 0.0), dist, len(r)


def word_error_rate(ref: str, hyp: str) -> tuple[float, int, int]:
    r = normalize_text(ref, remove_spaces=False).split()
    h = normalize_text(hyp, remove_spaces=False).split()
    dist = levenshtein(r, h)
    return (dist / len(r) if r else 0.0), dist, len(r)


def script_flags(text: str) -> dict:
    han = sum(1 for ch in text if "\u4e00" <= ch <= "\u9fff")
    latin = sum(1 for ch in text if ("a" <= ch.lower() <= "z"))
    return {"han_chars": han, "latin_chars": latin, "contains_zh": han > 0, "contains_en": latin >= 3}


def evaluate(reference: str, language: str, hypothesis: str) -> dict:
    result = {"hypothesis": hypothesis, **script_flags(hypothesis)}
    if language == "zh":
        cer, dist, n = char_error_rate(reference, hypothesis)
        result.update({"cer": round(cer, 4), "cer_edits": dist, "cer_ref_len": n})
    elif language == "en":
        wer, dist, n = word_error_rate(reference, hypothesis)
        result.update({"wer": round(wer, 4), "wer_word_edits": dist, "wer_ref_words": n})
    elif language == "mixed":
        cer, dist, n = char_error_rate(reference, hypothesis)
        result.update({"mixed_cer": round(cer, 4), "mixed_edits": dist, "mixed_ref_len": n})
    else:
        raise ValueError(language)
    return result


def script_for_language(language: str) -> str:
    return {"zh": "zh", "en": "en", "mixed": "zh"}[language]


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--models", nargs="+", default=["tiny", "base"], choices=list(MODELS))
    parser.add_argument("--threads", type=int, default=4)
    parser.add_argument("--repeats", type=int, default=2)
    parser.add_argument("--audio-dir", default=str(ROOT / "benchmarks/audio"))
    parser.add_argument("--out-dir", default=str(ROOT / "benchmarks/results"))
    args = parser.parse_args()

    audio_dir = Path(args.audio_dir)
    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    manifest = json.loads((audio_dir / "manifest.json").read_text(encoding="utf-8"))

    # Pre-compute mel features once per clip (front-end is independent of the model).
    clips = []
    for item in manifest:
        audio, original_sr = load_audio_16k(audio_dir / item["file"])
        if audio.size > WINDOW_SAMPLES:
            audio = audio[:WINDOW_SAMPLES]
        t0 = time.perf_counter()
        mel = log_mel_spectrogram(audio)
        mel_ms = (time.perf_counter() - t0) * 1000.0
        clips.append(
            {
                "item": item,
                "audio": audio,
                "mel": mel,
                "mel_ms": mel_ms,
                "original_sr": original_sr,
                "duration_s": audio.size / SAMPLE_RATE,
            }
        )

    report = {
        "generated_at": time.strftime("%Y-%m-%dT%H:%M:%S%z"),
        "host": {
            "platform": sys.platform,
            "python": sys.version.split()[0],
            "numpy": np.__version__,
            "threads": args.threads,
            "repeats": args.repeats,
        },
        "models": {},
    }

    for model_key in args.models:
        info = MODELS[model_key]
        if not info["model"].exists():
            print(f"missing model {info['model']}", file=sys.stderr)
            return 2
        print(f"loading {info['label']} ...", flush=True)
        gc.collect()
        before_load = rss_mb()
        model = WhisperTflite(info["model"], info["tokenizer"], num_threads=args.threads)
        after_load = rss_mb()
        model_result = {
            "label": info["label"],
            "model_file": str(info["model"].relative_to(ROOT)),
            "model_bytes": info["model"].stat().st_size,
            "model_file_mb": round(info["model"].stat().st_size / 1e6, 2),
            "tokenizer_bytes": info["tokenizer"].stat().st_size,
            "load_ms": round(model.load_ms, 2),
            "rss_before_load_mb": round(before_load, 1),
            "rss_after_load_mb": round(after_load, 1),
            "rss_delta_mb": round(after_load - before_load, 1),
            "runs": [],
        }

        for clip in clips:
            item = clip["item"]
            lang = item["language"]
            modes = ["auto", script_for_language(lang)]
            if lang == "mixed":
                modes = ["auto", "zh", "en"]
            for mode in modes:
                total_times = []
                first_result = None
                for rep in range(args.repeats):
                    result = model.transcribe(
                        clip["audio"],
                        language=mode,
                        mel=clip["mel"],
                    )
                    total_times.append(result.total_ms)
                    if first_result is None:
                        first_result = result
                    elif result.text != first_result.text:
                        print(f"WARN text changed across repeats: {item['id']} {mode}", flush=True)
                best_total = min(total_times)
                avg_total = sum(total_times) / len(total_times)
                metrics = evaluate(item["reference"], lang, first_result.text)
                run = {
                    "id": item["id"],
                    "language": lang,
                    "mode": mode,
                    "requested_language": mode,
                    "detected_language": first_result.language_detected,
                    "duration_s": round(clip["duration_s"], 3),
                    "mel_ms": round(clip["mel_ms"], 2),
                    "encode_ms": round(first_result.encode_ms, 2),
                    "decode_ms": round(first_result.decode_ms, 2),
                    "total_ms_first": round(first_result.total_ms, 2),
                    "total_ms_best": round(best_total, 2),
                    "total_ms_avg": round(avg_total, 2),
                    "total_ms_repeats": [round(t, 2) for t in total_times],
                    "decode_calls": first_result.decode_calls,
                    "generated_tokens": first_result.generated_tokens,
                    "first_text_latency_ms": None
                    if first_result.first_text_latency_ms is None
                    else round(first_result.first_text_latency_ms, 2),
                    "rtf_clip": round(best_total / (clip["duration_s"] * 1000.0), 4),
                    "rtf_30s_window": round(best_total / 30000.0, 4),
                    "rtf_clip_first": round(first_result.total_ms / (clip["duration_s"] * 1000.0), 4),
                    **metrics,
                }
                model_result["runs"].append(run)
                print(
                    f"  {item['id']:15s} {mode:4s} detect={str(first_result.language_detected):4s} "
                    f"dur={clip['duration_s']:5.2f}s total={best_total:7.1f}ms "
                    f"metric={ {k: v for k, v in metrics.items() if k in ('cer','wer','mixed_cer')} } "
                    f"zh/en chars={metrics['han_chars']}/{metrics['latin_chars']}",
                    flush=True,
                )

        model_result["rss_after_benchmark_mb"] = round(rss_mb(), 1)
        report["models"][model_key] = model_result
        del model
        gc.collect()

    (out_dir / "benchmark.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    write_markdown(report, out_dir / "benchmark.md")
    print(f"wrote {out_dir / 'benchmark.json'} and {out_dir / 'benchmark.md'}", flush=True)
    return 0


def write_markdown(report: dict, path: Path) -> None:
    lines: list[str] = []
    host = report["host"]
    lines.append("# Whisper TFLite desktop benchmark (Phase 1)\n")
    lines.append(f"- Generated: {report['generated_at']}")
    lines.append(f"- Host: {host['platform']} / Python {host['python']} / numpy {host['numpy']} / threads={host['threads']} / repeats={host['repeats']}")
    lines.append("- Timing is on this host CPU (XNNPACK), not on an Android device. `total_ms_best` = min of repeats.")
    lines.append("- `rtf_clip` = total_ms_best / actual clip duration; `rtf_30s_window` = total_ms_best / 30 s (Whisper always processes a 30 s window).\n")

    for key, model in report["models"].items():
        lines.append(f"## {model['label']}\n")
        lines.append(
            f"- File: `{model['model_file']}` — {model['model_file_mb']} MB "
            f"({model['model_bytes']} bytes); tokenizer {model['tokenizer_bytes']} bytes"
        )
        lines.append(f"- Model load+allocate: {model['load_ms']} ms")
        lines.append(
            f"- Process RSS: before {model['rss_before_load_mb']} MB → after load {model['rss_after_load_mb']} MB "
            f"(+{model['rss_delta_mb']} MB) → after benchmark {model['rss_after_benchmark_mb']} MB\n"
        )
        lines.append(
            "| Clip | Lang | Mode | Detected | Dur (s) | Total best (ms) | Encode (ms) | Decode (ms) | Calls | RTF clip | RTF 30s | CER/WER |"
        )
        lines.append("|---|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|")
        for run in model["runs"]:
            metric = run.get("cer")
            mname = "CER"
            if metric is None:
                metric = run.get("wer")
                mname = "WER"
            if metric is None:
                metric = run.get("mixed_cer")
                mname = "mixedCER"
            lines.append(
                f"| {run['id']} | {run['language']} | {run['mode']} | {run['detected_language']} | {run['duration_s']:.2f} | "
                f"{run['total_ms_best']:.1f} | {run['encode_ms']:.1f} | {run['decode_ms']:.1f} | {run['decode_calls']} | "
                f"{run['rtf_clip']:.3f} | {run['rtf_30s_window']:.3f} | {mname} {metric * 100:.2f}% |"
            )
        lines.append("")
        lines.append("### Transcripts\n")
        lines.append("| Clip | Mode | Reference | Hypothesis |")
        lines.append("|---|---|---|---|")
        refs = {r["id"]: None for r in model["runs"]}
        # Pull references from manifest for display.
        manifest = json.loads((ROOT / "benchmarks/audio/manifest.json").read_text(encoding="utf-8"))
        ref_map = {m["id"]: m["reference"] for m in manifest}
        for run in model["runs"]:
            ref = ref_map.get(run["id"], "")
            hyp = run["hypothesis"].replace("|", "\\|").replace("\n", " ")
            ref = ref.replace("|", "\\|")
            lines.append(f"| {run['id']} | {run['mode']} | {ref} | {hyp} |")
        lines.append("")

        # Aggregate auto-mode quality.
        for lang, metric_key, label in [("zh", "cer", "Chinese CER"), ("en", "wer", "English WER")]:
            vals = [r[metric_key] for r in model["runs"] if r["language"] == lang and r["mode"] == "auto" and metric_key in r]
            if vals:
                macro = sum(vals) / len(vals)
                ref_len = sum(r.get("cer_ref_len") or r.get("wer_ref_words") or 0 for r in model["runs"] if r["language"] == lang and r["mode"] == "auto")
                edits = sum(r.get("cer_edits") or r.get("wer_word_edits") or 0 for r in model["runs"] if r["language"] == lang and r["mode"] == "auto")
                micro = edits / ref_len if ref_len else 0.0
                lines.append(f"- Auto mode {label}: macro average {macro * 100:.2f}%, corpus-level {micro * 100:.2f}% ({edits}/{ref_len}); clips={len(vals)}")
        lines.append("")

    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


if __name__ == "__main__":
    raise SystemExit(main())
