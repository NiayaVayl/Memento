#!/usr/bin/env python3
"""Simulated chunked streaming for the Phase 1 candidates.

Important: neither Whisper-Tiny/Base nor SenseVoice-Small is a native streaming model. Whisper
is a 30 s encoder-decoder; SenseVoice is a bucketed CTC encoder (sv_63 / sv_125 / sv_250 /
sv_500 up to ~3.8 / 7.5 / 15 / 30 s). The LiteRT ASR sample itself runs these non-streaming
models with overlapping windows. This script measures what that actually costs.

For each streaming tick (end time t, 1 s stride) we transcribe the trailing window
(min(MAX_WINDOW, t) seconds, zero-padded inside the model's 30 s / bucket input), as a real
"latest window" client would. Compute time is measured on this host CPU; simulated wall-clock
output time = window availability time + compute time (assuming ticks are processed in order and
the device keeps up).

Usage:  PYTHONPATH=.tools/py python benchmarks/streaming_sim.py
Output: benchmarks/results/streaming_sim.json / .md
"""

from __future__ import annotations

import json
import math
import time
from pathlib import Path

import numpy as np

from sensevoice_tflite import SenseVoiceTflite, SAMPLE_RATE
from whisper_tflite import (
    WhisperTflite,
    load_audio_16k,
    log_mel_spectrogram,
)

ROOT = Path(__file__).resolve().parent.parent
AUDIO_DIR = ROOT / "benchmarks/audio"
OUT_DIR = ROOT / "benchmarks/results"
STRIDE_S = 1.0
SENSEVOICE_MAX_WINDOW_S = 3.7
SENSEVOICE_BUCKETS = [63, 125, 250, 500]


def stream_windows(total_s: float, max_window_s: float, stride_s: float = STRIDE_S) -> list[tuple[float, float, float]]:
    """Return (start_s, end_s, available_s) windows at 1 s ticks, ending at clip end."""
    windows = []
    tick = stride_s
    end = 0.0
    while True:
        end = min(tick, total_s)
        start = max(0.0, end - max_window_s)
        if end - start > 0.05:
            windows.append((start, end, end))
        if end >= total_s - 1e-6:
            break
        tick += stride_s
    return windows


def simulate_sensevoice(model: SenseVoiceTflite, audio: np.ndarray, max_window_s: float) -> dict:
    total_s = audio.size / SAMPLE_RATE
    windows = stream_windows(total_s, max_window_s)
    rows = []
    total_compute_ms = 0.0
    first_partial = None
    for start, end, available in windows:
        segment = audio[int(round(start * SAMPLE_RATE)) : int(round(end * SAMPLE_RATE))]
        r = model.transcribe(segment, language="auto", textnorm="withitn")
        total_compute_ms += r.total_ms
        out_time = available + r.total_ms / 1000.0
        if first_partial is None and r.text.strip():
            first_partial = {"window_end_s": available, "compute_ms": round(r.total_ms, 2),
                             "output_time_s": round(out_time, 3), "text": r.text}
        rows.append({
            "start_s": round(start, 2), "end_s": round(end, 2), "available_s": round(available, 2),
            "signature": r.signature, "feature_ms": round(r.feature_ms, 2), "inference_ms": round(r.inference_ms, 2),
            "total_ms": round(r.total_ms, 2), "detected_language": r.language_detected, "text": r.text,
            "output_time_s": round(out_time, 3),
        })
    return {
        "engine": "SenseVoice-Small Q8 (bucketed CTC)",
        "max_window_s": max_window_s,
        "stride_s": STRIDE_S,
        "audio_duration_s": round(total_s, 3),
        "windows": len(rows),
        "total_compute_ms": round(total_compute_ms, 2),
        "rtf_stream": round(total_compute_ms / (total_s * 1000.0), 4),
        "compute_slack_ms": round(total_s * 1000.0 - total_compute_ms, 1),
        "first_partial": first_partial,
        "updates": rows,
    }


def simulate_whisper(model: WhisperTflite, audio: np.ndarray, max_window_s: float) -> dict:
    total_s = audio.size / SAMPLE_RATE
    windows = stream_windows(total_s, max_window_s)
    rows = []
    total_compute_ms = 0.0
    first_partial = None
    for start, end, available in windows:
        segment = audio[int(round(start * SAMPLE_RATE)) : int(round(end * SAMPLE_RATE))]
        r = model.transcribe(segment, language="auto")
        total_compute_ms += r.total_ms
        out_time = available + r.total_ms / 1000.0
        if first_partial is None and r.text.strip():
            first_partial = {"window_end_s": available, "compute_ms": round(r.total_ms, 2),
                             "output_time_s": round(out_time, 3), "text": r.text}
        rows.append({
            "start_s": round(start, 2), "end_s": round(end, 2), "available_s": round(available, 2),
            "total_ms": round(r.total_ms, 2), "encode_ms": round(r.encode_ms, 2), "decode_ms": round(r.decode_ms, 2),
            "detected_language": r.language_detected, "text": r.text, "output_time_s": round(out_time, 3),
        })
    return {
        "engine": "Whisper (30 s window, non-streaming)",
        "max_window_s": max_window_s,
        "stride_s": STRIDE_S,
        "audio_duration_s": round(total_s, 3),
        "windows": len(rows),
        "total_compute_ms": round(total_compute_ms, 2),
        "rtf_stream": round(total_compute_ms / (total_s * 1000.0), 4),
        "compute_slack_ms": round(total_s * 1000.0 - total_compute_ms, 1),
        "first_partial": first_partial,
        "updates": rows,
    }


def write_markdown(report: dict, path: Path) -> None:
    lines = ["# Simulated chunked streaming (Phase 1)\n"]
    lines.append(f"- Generated: {report['generated_at']}")
    lines.append(f"- Audio clips: {', '.join(report['clips'])}")
    lines.append(f"- Stride: {STRIDE_S} s; each tick transcribes the trailing window of up to the engine's max chunk window.")
    lines.append("- None of these models is natively streaming. 'output_time_s' = window availability + measured compute time on this host CPU (assumes the device keeps up and processes ticks in order).\n")
    for key, sim in report["simulations"].items():
        lines.append(f"## {key}\n")
        lines.append(f"- Engine: {sim['engine']}; max window {sim['max_window_s']} s; audio {sim['audio_duration_s']} s; windows {sim['windows']}")
        lines.append(f"- Total compute: {sim['total_compute_ms']:.1f} ms; streaming RTF: {sim['rtf_stream']}; compute slack: {sim['compute_slack_ms']} ms")
        fp = sim["first_partial"]
        if fp:
            lines.append(f"- First non-empty partial: at window end {fp['window_end_s']} s, compute {fp['compute_ms']} ms, output_time_s={fp['output_time_s']}, text={fp['text']!r}")
        else:
            lines.append("- First non-empty partial: none")
        lines.append("")
        lines.append("| Start (s) | End (s) | Avail (s) | Compute (ms) | Output at (s) | Lang | Text |")
        lines.append("|---:|---:|---:|---:|---:|---|---|")
        for row in sim["updates"]:
            text = row["text"].replace("|", "\\|")
            lines.append(f"| {row['start_s']} | {row['end_s']} | {row['available_s']} | {row['total_ms']} | {row['output_time_s']} | {row['detected_language']} | {text} |")
        lines.append("")
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def main() -> int:
    clips = ["mixed_zh_en.wav", "fleurs_zh_05.wav"]
    report = {"generated_at": time.strftime("%Y-%m-%dT%H:%M:%S%z"), "clips": clips, "simulations": {}}

    sv = SenseVoiceTflite(
        ROOT / ".tools/models/sensevoice-small/sensevoice_small_q8.tflite",
        ROOT / ".tools/models/sensevoice-small/tokens.txt",
        ROOT / ".tools/models/sensevoice-small/cmvn.json",
        num_threads=4,
    )
    for clip in clips:
        audio, _ = load_audio_16k(AUDIO_DIR / clip)
        report["simulations"][f"SenseVoice-Small Q8 · {clip}"] = simulate_sensevoice(sv, audio, SENSEVOICE_MAX_WINDOW_S)
        print("done SenseVoice", clip, flush=True)
    del sv

    # Whisper uses a longer chunk window (official sample uses 5 s windows) because its fixed
    # 30 s encoder makes short windows comparatively expensive.
    for model_key, model_file in [
        ("whisper-tiny", "whisper_tiny_30s_i8.tflite"),
        ("whisper-base", "whisper_base_30s_i8.tflite"),
    ]:
        model = WhisperTflite(
            ROOT / f".tools/models/{model_key}/{model_file}",
            ROOT / f".tools/models/{model_key}/tokenizer.json",
            num_threads=4,
        )
        clip = clips[0]
        audio, _ = load_audio_16k(AUDIO_DIR / clip)
        report["simulations"][f"{model_key} · {clip}"] = simulate_whisper(model, audio, 5.0)
        print("done", model_key, clip, flush=True)
        del model

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    (OUT_DIR / "streaming_sim.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    write_markdown(report, OUT_DIR / "streaming_sim.md")
    print("wrote streaming_sim.json/.md", flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
